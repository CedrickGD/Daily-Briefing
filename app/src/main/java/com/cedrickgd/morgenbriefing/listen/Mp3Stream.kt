package com.cedrickgd.morgenbriefing.listen

import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaFormat
import android.util.Log
import java.io.IOException
import java.nio.ByteOrder

/** What an MP3 frame header says (MPEG-1/2/2.5, Layer III only: all the service sends). */
internal data class Mp3Header(val sampleRate: Int, val channels: Int, val frameBytes: Int, val samples: Int) {
    companion object {
        private val BITRATES_V1 = intArrayOf(0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320)
        private val BITRATES_V2 = intArrayOf(0, 8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160)
        private val RATES_V1 = intArrayOf(44_100, 48_000, 32_000)

        /** The header at [at] in [data]; null when these four bytes are not a Layer III frame header. */
        fun parse(data: ByteArray, at: Int): Mp3Header? {
            if (at + 4 > data.size) return null
            val b1 = data[at + 1].toInt() and 0xFF
            val b2 = data[at + 2].toInt() and 0xFF
            val b3 = data[at + 3].toInt() and 0xFF
            if ((data[at].toInt() and 0xFF) != 0xFF || (b1 and 0xE0) != 0xE0) return null
            val version = (b1 shr 3) and 0x3 // 3 = MPEG-1, 2 = MPEG-2, 0 = MPEG-2.5
            val layer = (b1 shr 1) and 0x3 // 1 = Layer III
            val bitrateIndex = b2 shr 4
            val rateIndex = (b2 shr 2) and 0x3
            if (version == 1 || layer != 1 || bitrateIndex == 0 || bitrateIndex == 15 || rateIndex == 3) return null
            val bitrate = (if (version == 3) BITRATES_V1 else BITRATES_V2)[bitrateIndex] * 1000
            val sampleRate = RATES_V1[rateIndex] shr (if (version == 3) 0 else if (version == 2) 1 else 2)
            val padding = (b2 shr 1) and 0x1
            val samples = if (version == 3) 1152 else 576
            return Mp3Header(
                sampleRate = sampleRate,
                channels = if ((b3 shr 6) == 3) 1 else 2,
                frameBytes = samples / 8 * bitrate / sampleRate + padding,
                samples = samples,
            )
        }
    }
}

/**
 * Cuts an MP3 that arrives in arbitrary pieces into whole frames (a decoder wants them whole).
 * An ID3 tag at the start and bytes that are no frame are skipped. Pure.
 */
internal class Mp3Frames {
    private var pending = ByteArray(0)
    private var started = false

    /** The header of the first frame seen; null until then. */
    var header: Mp3Header? = null
        private set

    /** Adds [piece] and returns the whole frames now available, in order (one array, frame after frame); empty when none is complete yet. */
    fun add(piece: ByteArray): ByteArray {
        val data = if (pending.isEmpty()) piece else pending + piece
        var at = 0
        if (!started) {
            if (data.size < 10) {
                pending = data
                return EMPTY
            }
            at = id3Length(data)
            if (at > data.size) {
                // The tag is longer than what arrived: wait for the rest.
                pending = data
                return EMPTY
            }
            started = true
        }
        val start = firstFrame(data, at)
        var end = start
        while (true) {
            val frame = Mp3Header.parse(data, end) ?: break
            if (end + frame.frameBytes > data.size) break
            if (header == null) header = frame
            end += frame.frameBytes
        }
        // What follows is the start of the next frame, or bytes the next call skips.
        pending = data.copyOfRange(end, data.size)
        return if (end > start) data.copyOfRange(start, end) else EMPTY
    }

    /** The first position from [from] on where a frame header stands (or could, once more bytes arrive). */
    private fun firstFrame(data: ByteArray, from: Int): Int {
        var at = from
        while (at + 4 <= data.size && Mp3Header.parse(data, at) == null) at++
        return at
    }

    /** Length of an ID3v2 tag at the start of [data] (header and body); 0 without one. */
    private fun id3Length(data: ByteArray): Int {
        if (data[0] != 'I'.code.toByte() || data[1] != 'D'.code.toByte() || data[2] != '3'.code.toByte()) return 0
        val size = ((data[6].toInt() and 0x7F) shl 21) or ((data[7].toInt() and 0x7F) shl 14) or
            ((data[8].toInt() and 0x7F) shl 7) or (data[9].toInt() and 0x7F)
        return 10 + size
    }

    private companion object {
        val EMPTY = ByteArray(0)
    }
}

/**
 * Decodes an MP3 stream to mono float samples while it arrives (Android's own decoder).
 * One per stream: [feed] the pieces, [finish] when the stream ends, [release] always.
 */
internal class Mp3StreamDecoder(private val onSamples: (FloatArray) -> Boolean) {
    private val frames = Mp3Frames()
    private var codec: MediaCodec? = null
    private val info = MediaCodec.BufferInfo()
    private var channels = 1
    private var float = false
    private var queuedSamples = 0L
    private var stopped = false

    /** The sample rate of the decoded audio; 0 until the first frame arrived. */
    var sampleRate = 0
        private set

    /** Decodes what [piece] completes. False once [onSamples] asked to stop. */
    fun feed(piece: ByteArray): Boolean {
        val whole = frames.add(piece)
        if (whole.isEmpty()) return !stopped
        val header = frames.header ?: return !stopped
        val decoder = codec ?: start(header)
        var offset = 0
        while (offset < whole.size && !stopped) {
            val index = decoder.dequeueInputBuffer(WAIT_US)
            if (index >= 0) {
                val buffer = decoder.getInputBuffer(index) ?: throw IOException("no decoder input buffer")
                // Whole frames only: as many as fit.
                val count = (minOf(buffer.capacity(), whole.size - offset) / header.frameBytes).coerceAtLeast(1) * header.frameBytes
                val length = minOf(count, whole.size - offset)
                buffer.clear()
                buffer.put(whole, offset, length)
                decoder.queueInputBuffer(index, 0, length, queuedSamples * 1_000_000L / header.sampleRate, 0)
                queuedSamples += (length / header.frameBytes).toLong() * header.samples
                offset += length
            }
            drain(decoder, untilEnd = false)
        }
        return !stopped
    }

    /** The stream is complete: decodes what is still inside the decoder. */
    fun finish() {
        val decoder = codec ?: return
        if (stopped) return
        while (true) {
            val index = decoder.dequeueInputBuffer(WAIT_US)
            if (index >= 0) {
                decoder.queueInputBuffer(index, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                break
            }
            drain(decoder, untilEnd = false)
        }
        drain(decoder, untilEnd = true)
    }

    fun release() {
        val decoder = codec ?: return
        codec = null
        try {
            decoder.stop()
        } catch (e: IllegalStateException) {
            Log.w(TAG, "Decoder stop failed", e)
        }
        decoder.release()
    }

    private fun start(header: Mp3Header): MediaCodec {
        val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_MPEG, header.sampleRate, header.channels)
        sampleRate = header.sampleRate
        channels = header.channels
        return MediaCodec.createDecoderByType(MediaFormat.MIMETYPE_AUDIO_MPEG).also {
            it.configure(format, null, null, 0)
            it.start()
            codec = it
        }
    }

    private fun drain(decoder: MediaCodec, untilEnd: Boolean) {
        val deadline = System.nanoTime() + END_LIMIT_NS
        while (!stopped) {
            val index = decoder.dequeueOutputBuffer(info, if (untilEnd) WAIT_US else 0)
            when {
                index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    val format = decoder.outputFormat
                    channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    float = format.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                        format.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
                }
                index >= 0 -> {
                    if (info.size > 0) {
                        val buffer = decoder.getOutputBuffer(index)
                        if (buffer != null) {
                            buffer.position(info.offset)
                            buffer.limit(info.offset + info.size)
                            if (!onSamples(samples(buffer.order(ByteOrder.nativeOrder())))) stopped = true
                        }
                    }
                    decoder.releaseOutputBuffer(index, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
                }
                !untilEnd -> return
                System.nanoTime() > deadline -> return
            }
        }
    }

    /** The buffer's PCM (16 bit or float, any channel count) as mono float. */
    private fun samples(buffer: java.nio.ByteBuffer): FloatArray {
        val out: FloatArray
        if (float) {
            val source = buffer.asFloatBuffer()
            out = FloatArray(source.remaining() / channels)
            for (i in out.indices) {
                var sum = 0f
                repeat(channels) { sum += source.get() }
                out[i] = sum / channels
            }
        } else {
            val source = buffer.asShortBuffer()
            out = FloatArray(source.remaining() / channels)
            for (i in out.indices) {
                var sum = 0
                repeat(channels) { sum += source.get() }
                out[i] = sum / (32768f * channels)
            }
        }
        return out
    }

    private companion object {
        const val TAG = "Mp3StreamDecoder"
        const val WAIT_US = 10_000L
        const val END_LIMIT_NS = 2_000_000_000L
    }
}
