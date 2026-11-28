package com.cedrickgd.morgenbriefing.listen

import com.cedrickgd.morgenbriefing.data.model.ListenSettings

/** The three kinds of voice the app reads with. */
enum class VoiceKind {
    /** Microsoft's online voices: the most natural, need the internet. */
    ONLINE,

    /** Piper voices stored on the phone: natural, no internet. */
    DEVICE,

    /** The phone's own text-to-speech engine. */
    PHONE,
}

/** One way to read a language aloud. */
sealed interface VoiceRoute {
    val kind: VoiceKind

    data class Online(val voice: OnlineVoice) : VoiceRoute {
        override val kind get() = VoiceKind.ONLINE
    }

    data class Device(val voice: NeuralVoice) : VoiceRoute {
        override val kind get() = VoiceKind.DEVICE
    }

    /** The phone's engine with [voiceName], or with the voice it picks itself (null, see [VoiceChoice]). */
    data class Phone(val voiceName: String?) : VoiceRoute {
        override val kind get() = VoiceKind.PHONE
    }
}

/** What reads a language right now, and what takes over when that does not work. */
data class VoicePlan(
    /** In order: the first one reads; when it fails, the next one continues. Never empty, always ends with the phone. */
    val routes: List<VoiceRoute>,
    /** An online voice should read (chosen, or "Automatisch" with online voices allowed) but cannot right now. */
    val onlineMissed: Boolean,
) {
    val first: VoiceRoute get() = routes.first()
}

/** What the phone can do at this moment. */
data class VoiceMeans(
    /** There is a connection, and the service did not just fail. */
    val online: Boolean,
    /** Ids of the voices stored on the phone (the bundled one included). */
    val installed: Set<String>,
    /** The speech library exists for this phone ([NeuralRuntime.supported]). */
    val deviceVoices: Boolean,
    /** A budget phone: the stored voices are too slow to be picked automatically there. */
    val slowPhone: Boolean = false,
    /** Stored voices that failed to load in this process. */
    val broken: Set<String> = emptySet(),
)

/**
 * Decides which voice reads a language. Pure.
 *
 * * A chosen voice reads. An online voice that cannot be reached, or a stored voice that is gone,
 *   hands over to the best voice that works offline.
 * * "Automatisch" (nothing chosen): online when allowed and reachable, else a voice stored on the
 *   phone, else the phone's own voice.
 * * "Nur offline" ([ListenSettings.offlineOnly]) takes every online voice out, also a chosen one.
 */
internal object VoiceRoutes {
    fun plan(language: String, settings: ListenSettings, means: VoiceMeans, country: String? = null): VoicePlan {
        // A voice an earlier version offered and this one dropped counts as no choice: "Automatisch" reads.
        val stored = settings.voiceFor(language)?.takeUnless { key ->
            NeuralVoiceIds.idOf(key)?.let { id -> NeuralVoiceCatalog.forLanguage(language).none { it.id == id } } == true
        }
        val gender = settings.voicePreference.gender
        val onlineName = OnlineVoiceIds.nameOf(stored)
        val deviceId = NeuralVoiceIds.idOf(stored)
        val phoneName = stored?.takeIf { onlineName == null && deviceId == null }

        val wantedOnline: OnlineVoice? = when {
            settings.offlineOnly -> null
            onlineName != null -> OnlineVoiceCatalog.find(language, onlineName)
            stored == null -> OnlineVoiceCatalog.default(language, gender, country)
            else -> null
        }
        val routes = mutableListOf<VoiceRoute>()
        if (wantedOnline != null && means.online) routes += VoiceRoute.Online(wantedOnline)

        val usable = if (means.deviceVoices) means.installed - means.broken else emptySet()
        val chosenDevice = NeuralVoiceCatalog.byId(deviceId)?.takeIf { it.id in usable && it.language == language }
        if (chosenDevice != null) routes += VoiceRoute.Device(chosenDevice)

        if (phoneName != null) {
            routes += VoiceRoute.Phone(phoneName)
        } else {
            // Nothing chosen that works offline: the best stored voice, unless the phone is too slow for it.
            if (chosenDevice == null && !means.slowPhone) {
                NeuralVoiceCatalog.best(language, usable, gender)?.let { routes += VoiceRoute.Device(it) }
            }
            routes += VoiceRoute.Phone(null)
        }
        return VoicePlan(routes, onlineMissed = wantedOnline != null && !means.online)
    }
}
