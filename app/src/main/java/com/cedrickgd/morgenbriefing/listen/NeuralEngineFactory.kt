package com.cedrickgd.morgenbriefing.listen

import android.content.Context
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig

/**
 * The speech library behind the voices stored on the phone: sherpa-onnx 1.13.8 (Apache-2.0, ONNX
 * Runtime linked statically; MIT), whose native library contains espeak-ng (GPL-3.0) for Piper's
 * phonemes. `app/libs/sherpa-onnx-tts-1.13.8.aar` is the release's static-link AAR reduced to
 * arm64-v8a, armeabi-v7a and x86_64 (the build keeps x86_64 for debug only). Throws when the
 * library does not load; [NeuralRuntime] remembers that.
 */
internal fun createNeuralEngine(context: Context): NeuralEngine {
    System.loadLibrary("sherpa-onnx-jni")
    return SherpaEngine(context)
}

private class SherpaEngine(private val context: Context) : NeuralEngine {
    override fun open(voice: NeuralVoice, files: NeuralVoiceFiles): NeuralSynth {
        // The voice that ships with the app: its phoneme data has to be real files.
        if (files.bundled) BundledVoice.unpackData(context, files)
        val config = OfflineTtsConfig().apply {
            model = OfflineTtsModelConfig().apply {
                vits = OfflineTtsVitsModelConfig().apply {
                    model = files.model.path
                    tokens = files.tokens.path
                    dataDir = files.dataDir.path
                }
                // Two cores keep up with real time on budget phones and leave the rest to the UI.
                numThreads = 2
                provider = "cpu"
            }
            // One sentence per call: NeuralSpeaker already hands over single sentences.
            maxNumSentences = 1
        }
        // Model and tokens of the bundled voice are read straight from the APK.
        val tts = if (files.bundled) OfflineTts(assetManager = context.assets, config = config) else OfflineTts(config = config)
        return SherpaSynth(tts, voice.speaker)
    }
}

private class SherpaSynth(private val tts: OfflineTts, private val speaker: Int) : NeuralSynth {
    override val sampleRate: Int = tts.sampleRate()

    override fun generate(text: String, speed: Float, pitch: Float, onSamples: (FloatArray) -> Boolean) {
        tts.generateWithCallback(text, speaker, speed, SamplesCallback(onSamples))
    }

    override fun release() = tts.release()
}

/**
 * The callback the native library calls per chunk of audio. It looks the method up by its JVM
 * signature, `invoke([F)Ljava/lang/Integer;`, which a Kotlin lambda (compiled to invokedynamic)
 * does not have: it only has the erased `invoke(Object)`, and the call aborts the process. A real
 * class gets the typed method; ProGuard keeps it (`proguard-rules.pro`).
 */
internal class SamplesCallback(private val onSamples: (FloatArray) -> Boolean) : (FloatArray) -> Int {
    override fun invoke(samples: FloatArray): Int = if (onSamples(samples)) 1 else 0
}
