package com.cedrickgd.morgenbriefing.listen

import android.content.Context
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.PlaybackParams
import android.os.Build
import android.os.Process
import android.util.Log
import java.io.File
import java.io.IOException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/** Text → audio with one voice (on the phone or online). Used from one thread at a time ([NeuralSpeaker]'s generator). */
internal interface NeuralSynth {
    val sampleRate: Int

    /** True when [generate] speaks at the asked pitch itself; else the speaker shifts the playback. */
    val appliesPitch: Boolean get() = false

    /** How [text] is cut into calls of [generate]: (start, end) in order, covering it without gaps. */
    fun ranges(text: String): List<Pair<Int, Int>> = NeuralSentences.ranges(text)

    /**
     * Generates [text] at [speed] (1 = the voice's own pace) and [pitch], handing samples to
     * [onSamples] as they come; false from it stops early. An [IOException] means the voice is
     * not available right now (no network): the reading goes on with another voice. Any other
     * exception skips this piece of text.
     */
    fun generate(text: String, speed: Float, pitch: Float, onSamples: (FloatArray) -> Boolean)

    fun release()
}

/** A voice the speaker can open: [key] tells two voices apart, [open] loads it (on the generator thread). */
internal class SpeechSource(val key: String, val open: () -> NeuralSynth)

/** Opens voices stored on the phone; one per process ([NeuralRuntime.engine]). */
internal interface NeuralEngine {
    /** Loads [voice] from [files]; throws when the model cannot be read. */
    fun open(voice: NeuralVoice, files: NeuralVoiceFiles): NeuralSynth
}

/**
 * The speech library behind the voices stored on the phone. [supported] only looks whether the
 * library was installed for this phone's processor and loads nothing, so the settings can list
 * the voices for free; [engine] loads it, on the first reading or sample with such a voice.
 */
internal object NeuralRuntime {
    private const val LIBRARY = "libsherpa-onnx-jni.so"

    @Volatile private var loaded: NeuralEngine? = null
    @Volatile private var failed = false
    @Volatile private var present: Boolean? = null

    /** The library is there for the processor the app runs on (looked up once). No library is loaded. */
    fun supported(context: Context): Boolean {
        if (failed) return false
        present?.let { return it }
        val dir = context.applicationInfo.nativeLibraryDir
        val found = try {
            dir != null && File(dir, LIBRARY).isFile && abiOf(File(dir).name) == Build.SUPPORTED_ABIS.firstOrNull()
        } catch (e: SecurityException) {
            false
        }
        present = found
        return found
    }

    /** The engine, loading the library on the first call (not on the main thread); null when it does not load. */
    fun engine(context: Context): NeuralEngine? {
        loaded?.let { return it }
        if (!supported(context)) return null
        return synchronized(this) {
            loaded ?: try {
                createNeuralEngine(context.applicationContext).also { loaded = it }
            } catch (e: Throwable) {
                Log.w("NeuralRuntime", "The speech library does not load", e)
                failed = true
                null
            }
        }
    }

    /**
     * The ABI of an install folder ("arm64" → "arm64-v8a"). An app whose libraries are translated
     * (ARM libraries on an x86 emulator) has another folder than the processor: no natural voices
     * there, the translated library crashes.
     */
    internal fun abiOf(folder: String): String = when (folder) {
        "arm64" -> "arm64-v8a"
        "arm" -> "armeabi-v7a"
        else -> folder
    }
}

/**
 * Reads parts of a [ListenScript] with a voice that produces audio itself (stored on the phone or
 * online): one thread generates sentence by sentence (so the first words come after one
 * sentence, not after a whole paragraph), another plays them through an [AudioTrack] while the
 * next sentences are generated, up to [AHEAD_SECONDS] ahead. Callbacks come on these threads,
 * tagged with the token of the [speak] call; [stop] silences at once.
 */
internal class NeuralSpeaker(private val listener: Listener) {
    interface Listener {
        /** Part [index] starts to sound. */
        fun onPartStart(token: Int, index: Int)

        /** The sentence at [start] (characters into the text handed over for part [index]) starts to sound. */
        fun onPartRange(token: Int, index: Int, start: Int)

        /** Part [index] (and its pause) has been played; for the last part, once it is really heard. */
        fun onPartDone(token: Int, index: Int)

        /**
         * The voice could not be loaded, is not reachable, or the audio output failed: what came
         * before character [start] of part [index] was heard, nothing more comes for [token].
         * [unavailable] = the voice itself is fine but cannot be reached right now (no network).
         */
        fun onFailed(token: Int, index: Int, start: Int, unavailable: Boolean)
    }

    private val generator: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread({ Process.setThreadPriority(Process.THREAD_PRIORITY_DEFAULT); runnable.run() }, "neural-voice").apply { isDaemon = true }
    }
    private val player: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread({ Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO); runnable.run() }, "neural-audio").apply { isDaemon = true }
    }

    @Volatile private var current: Session? = null

    // Generator thread only.
    private var synth: NeuralSynth? = null
    private var synthKey: String? = null

    // Player thread only (and [stop], which only pauses and flushes it).
    @Volatile private var track: AudioTrack? = null
    private var trackRate = 0

    /**
     * Speaks [parts] with [source]; the first of them is part number [firstIndex] of the script
     * (the callbacks use script numbers). Replaces whatever was playing.
     */
    fun speak(token: Int, source: SpeechSource, parts: List<SpeechPart>, firstIndex: Int, rate: Float, pitch: Float) {
        stop()
        val session = Session(token)
        current = session
        generator.execute { generate(session, source, parts, firstIndex, rate, pitch) }
        player.execute { play(session, pitch) }
    }

    /** Silences the voice now; callbacks of the stopped [speak] stop too. */
    fun stop() {
        val session = current ?: return
        current = null
        session.cancelled = true
        session.queue.clear()
        try {
            track?.let {
                it.pause()
                it.flush()
            }
        } catch (e: IllegalStateException) {
            Log.w(TAG, "AudioTrack stop failed", e)
        }
    }

    /** Frees the voice and the audio output (after a while without reading); the next [speak] loads them again. */
    fun release() {
        stop()
        generator.execute {
            synth?.release()
            synth = null
            synthKey = null
        }
        player.execute {
            track?.release()
            track = null
            trackRate = 0
        }
    }

    private fun generate(session: Session, source: SpeechSource, parts: List<SpeechPart>, firstIndex: Int, rate: Float, pitch: Float) {
        if (session.cancelled) return
        val active = try {
            loadSynth(source)
        } catch (e: Throwable) {
            Log.w(TAG, "Could not load ${source.key}", e)
            session.put(Item.Failed(firstIndex, 0, unavailable = e is IOException))
            return
        }
        session.limit = active.sampleRate.toLong() * AHEAD_SECONDS
        session.put(Item.Format(active.sampleRate, pitchByTrack = !active.appliesPitch))
        parts.forEachIndexed { i, part ->
            val index = firstIndex + i
            for ((start, end) in active.ranges(part.text)) {
                if (session.cancelled) return
                val sentence = part.text.substring(start, end).trim()
                if (sentence.isEmpty()) continue
                var announced = false
                try {
                    active.generate(sentence, rate.coerceIn(0.5f, 2f), pitch.coerceIn(0.5f, 2f)) { chunk ->
                        if (!announced) {
                            announced = true
                            session.put(Item.Start(index, start))
                        }
                        session.put(Item.Samples(chunk))
                        !session.cancelled
                    }
                } catch (e: IOException) {
                    if (session.cancelled) return
                    Log.w(TAG, "${source.key} is not reachable: ${e.message}")
                    session.put(Item.Failed(index, start, unavailable = true))
                    return
                } catch (e: Exception) {
                    // One sentence the voice cannot say: skip it, keep reading.
                    Log.w(TAG, "Sentence skipped", e)
                }
            }
            if (part.pauseAfterMs > 0) session.put(Item.Silence(part.pauseAfterMs))
            session.put(Item.PartEnd(index, last = i == parts.lastIndex))
        }
    }

    private fun loadSynth(source: SpeechSource): NeuralSynth {
        synth?.takeIf { synthKey == source.key }?.let { return it }
        synth?.release()
        synth = null
        synthKey = null
        return source.open().also {
            synth = it
            synthKey = source.key
        }
    }

    private fun play(session: Session, pitch: Float) {
        var output: AudioTrack? = null
        var written = 0L
        var started = -1
        while (!session.cancelled) {
            val item = session.take() ?: continue
            when (item) {
                is Item.Failed -> {
                    // What was generated before the failure is heard first; then the output rests.
                    output?.let {
                        drain(session, it, written)
                        if (!session.cancelled) it.pause()
                    }
                    if (!session.cancelled) listener.onFailed(session.token, item.index, item.start, item.unavailable)
                    return
                }
                is Item.Format -> {
                    output = try {
                        prepareTrack(item.sampleRate, if (item.pitchByTrack) pitch else 1f)
                    } catch (e: Exception) {
                        Log.w(TAG, "No audio output", e)
                        if (!session.cancelled) listener.onFailed(session.token, -1, 0, unavailable = false)
                        return
                    }
                    written = 0L
                }
                is Item.Start -> {
                    if (session.cancelled) return
                    if (item.index != started) {
                        started = item.index
                        listener.onPartStart(session.token, item.index)
                    }
                    listener.onPartRange(session.token, item.index, item.start)
                }
                is Item.Samples -> {
                    val out = output ?: return
                    written += write(session, out, item.samples) ?: return
                }
                is Item.Silence -> {
                    val out = output ?: return
                    written += write(session, out, FloatArray(trackRate * item.ms / 1000)) ?: return
                }
                is Item.PartEnd -> {
                    val out = output ?: return
                    if (item.last) {
                        drain(session, out, written)
                        if (session.cancelled) return
                        out.pause()
                    }
                    if (session.cancelled) return
                    listener.onPartDone(session.token, item.index)
                    if (item.last) return
                }
            }
        }
    }

    /** The track for [sampleRate], emptied and playing; reused while the voice's rate stays the same. */
    private fun prepareTrack(sampleRate: Int, pitch: Float): AudioTrack {
        val existing = track
        val audio = if (existing != null && trackRate == sampleRate) {
            existing
        } else {
            existing?.release()
            val minimum = AudioTrack.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT)
            AudioTrack.Builder()
                .setAudioAttributes(AudioFocus.attributes)
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setBufferSizeInBytes(maxOf(minimum, sampleRate / 4 * BYTES_PER_SAMPLE))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
                .also {
                    track = it
                    trackRate = sampleRate
                }
        }
        audio.pause()
        audio.flush()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                audio.playbackParams = PlaybackParams().setSpeed(1f).setPitch(pitch.coerceIn(0.5f, 2f))
            } catch (e: IllegalArgumentException) {
                Log.w(TAG, "Pitch $pitch not supported", e)
            }
        }
        audio.play()
        return audio
    }

    /** Writes [samples] in small pieces, so [stop] is heard within a fraction of a second; null when stopped or failed. */
    private fun write(session: Session, audio: AudioTrack, samples: FloatArray): Long? {
        var offset = 0
        while (offset < samples.size) {
            if (session.cancelled) return null
            val count = minOf(WRITE_PIECE, samples.size - offset)
            val result = audio.write(samples, offset, count, AudioTrack.WRITE_BLOCKING)
            if (result < 0) {
                Log.w(TAG, "AudioTrack.write failed: $result")
                if (!session.cancelled) listener.onFailed(session.token, -1, 0, unavailable = false)
                return null
            }
            offset += result
        }
        return samples.size.toLong()
    }

    /** Waits until everything written has been heard (at most a few seconds). */
    private fun drain(session: Session, audio: AudioTrack, written: Long) {
        val deadline = System.currentTimeMillis() + DRAIN_LIMIT_MS
        while (!session.cancelled && System.currentTimeMillis() < deadline) {
            val heard = audio.playbackHeadPosition.toLong() and 0xFFFFFFFFL
            if (heard >= written) return
            Thread.sleep(DRAIN_POLL_MS)
        }
    }

    private class Session(val token: Int) {
        @Volatile var cancelled = false
        val queue = LinkedBlockingQueue<Item>()

        /** Samples waiting in [queue]; the generator pauses above [limit]. */
        private val buffered = AtomicLong()

        @Volatile var limit = Long.MAX_VALUE

        /** Hands [item] to the player, waiting while the player still has [limit] samples to play. */
        fun put(item: Item) {
            while (!cancelled && buffered.get() > limit) Thread.sleep(POLL_MS / 2)
            if (cancelled) return
            if (item is Item.Samples) buffered.addAndGet(item.samples.size.toLong())
            queue.put(item)
        }

        fun take(): Item? {
            val item = queue.poll(POLL_MS, TimeUnit.MILLISECONDS) ?: return null
            if (item is Item.Samples) buffered.addAndGet(-item.samples.size.toLong())
            return item
        }
    }

    private sealed interface Item {
        data class Format(val sampleRate: Int, val pitchByTrack: Boolean) : Item

        /** The text from [start] of part [index] begins with the next samples. */
        data class Start(val index: Int, val start: Int) : Item

        class Samples(val samples: FloatArray) : Item

        data class Silence(val ms: Int) : Item

        data class PartEnd(val index: Int, val last: Boolean) : Item

        data class Failed(val index: Int, val start: Int, val unavailable: Boolean) : Item
    }

    private companion object {
        const val TAG = "NeuralSpeaker"
        const val BYTES_PER_SAMPLE = 4

        /** How much audio is generated ahead of the playback. */
        const val AHEAD_SECONDS = 20
        const val POLL_MS = 100L
        const val WRITE_PIECE = 2048
        const val DRAIN_LIMIT_MS = 5_000L
        const val DRAIN_POLL_MS = 20L
    }
}

/** The sentences of a part, for generating one at a time. Pure. */
internal object NeuralSentences {
    /** (start, end) of each sentence of [text], in order, covering it from the first sentence to the end. */
    fun ranges(text: String): List<Pair<Int, Int>> {
        if (text.isBlank()) return emptyList()
        val starts = mutableListOf<Int>()
        var from = 0
        for (sentence in splitSentences(text)) {
            val at = text.indexOf(sentence, from)
            if (at < 0) continue
            starts += at
            from = at + sentence.length
        }
        if (starts.isEmpty()) starts += 0
        return starts.mapIndexed { i, start -> start to (starts.getOrNull(i + 1) ?: text.length) }
    }
}
