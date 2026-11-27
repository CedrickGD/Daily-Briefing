package com.cedrickgd.morgenbriefing.listen

import android.util.Log

/**
 * An online voice as the speaker sees it: every few sentences one request to the service
 * ([EdgeClient]), decoded while it arrives, so the first words sound after about a second.
 * Speed and pitch travel in the request; the audio comes back as asked.
 */
internal class OnlineSynth(private val client: EdgeClient, private val voice: OnlineVoice) : NeuralSynth {
    override val sampleRate: Int = SAMPLE_RATE

    override val appliesPitch: Boolean = true

    override fun ranges(text: String): List<Pair<Int, Int>> = EdgeChunks.ranges(text)

    override fun generate(text: String, speed: Float, pitch: Float, onSamples: (FloatArray) -> Boolean) {
        val ssml = EdgeSsml.build(text, voice.shortName, speed, pitch)
        var heard = false
        var stop = false
        val pending = SampleBuffer(PIECE_SAMPLES) { chunk ->
            heard = true
            if (!onSamples(chunk)) stop = true
            !stop
        }
        var attempt = 0
        while (true) {
            try {
                request(ssml, pending) { stop }
                return
            } catch (e: OnlineVoiceException) {
                // A connection that breaks before the first sound is asked for once more; after that the reading moves on.
                if (heard || stop || attempt++ > 0) throw e
                pending.clear()
                Log.i(TAG, "${voice.shortName}: ${e.message}; asking once more")
                Thread.sleep(RETRY_PAUSE_MS)
            }
        }
    }

    private fun request(ssml: String, pending: SampleBuffer, stopped: () -> Boolean) {
        val stream = client.open(ssml, stopped)
        val decoder = Mp3StreamDecoder(pending::add)
        try {
            while (true) {
                val piece = stream.read() ?: break
                if (!decoder.feed(piece)) return
                if (decoder.sampleRate != 0 && decoder.sampleRate != SAMPLE_RATE) {
                    throw OnlineVoiceException("unexpected audio at ${decoder.sampleRate} Hz")
                }
            }
            decoder.finish()
            pending.flush()
        } catch (e: IllegalStateException) {
            // MediaCodec gave up (CodecException is one): the answer cannot be played.
            throw OnlineVoiceException("the audio does not decode", e)
        } finally {
            stream.cancel()
            decoder.release()
        }
    }

    override fun release() = Unit

    /** Joins the decoder's small buffers (24 ms each) into pieces of [size] samples. */
    private class SampleBuffer(private val size: Int, private val out: (FloatArray) -> Boolean) {
        private var buffer = FloatArray(size)
        private var filled = 0

        fun add(samples: FloatArray): Boolean {
            var offset = 0
            while (offset < samples.size) {
                val count = minOf(size - filled, samples.size - offset)
                samples.copyInto(buffer, filled, offset, offset + count)
                filled += count
                offset += count
                if (filled == size && !flush()) return false
            }
            return true
        }

        fun clear() {
            filled = 0
        }

        fun flush(): Boolean {
            if (filled == 0) return true
            val piece = buffer.copyOf(filled)
            filled = 0
            return out(piece)
        }
    }

    private companion object {
        const val TAG = "OnlineSynth"

        /** [EdgeEndpoint.OUTPUT_FORMAT] is 24 kHz. */
        const val SAMPLE_RATE = 24_000

        /** A fifth of a second per piece handed to the player. */
        const val PIECE_SAMPLES = SAMPLE_RATE / 5
        const val RETRY_PAUSE_MS = 300L
    }
}
