package com.cedrickgd.morgenbriefing.listen

import com.cedrickgd.morgenbriefing.data.model.ListenSettings

/** One choice in the voice picker of the settings. */
sealed interface PickerVoice {
    /** What `ListenSettings.voices` stores for this choice; null = automatic. */
    val key: String?
    val kind: VoiceKind?
    val gender: VoiceGender?

    /** "Automatisch": the app picks ([VoiceRoutes]). */
    data object Auto : PickerVoice {
        override val key: String? get() = null
        override val kind: VoiceKind? get() = null
        override val gender: VoiceGender? get() = null
    }

    data class Online(val voice: OnlineVoice) : PickerVoice {
        override val key get() = OnlineVoiceIds.choice(voice.shortName)
        override val kind get() = VoiceKind.ONLINE
        override val gender get() = voice.gender
    }

    /** A voice stored on the phone, or one that can be downloaded ([status]). */
    data class Device(val voice: NeuralVoice, val status: NeuralStatus) : PickerVoice {
        override val key get() = NeuralVoiceIds.choice(voice.id)
        override val kind get() = VoiceKind.DEVICE
        override val gender get() = voice.gender

        /** On the phone: it can be chosen and heard. */
        val ready: Boolean get() = status is NeuralStatus.Installed
    }

    /** A voice of the phone's text-to-speech engine. */
    data class Phone(val entry: VoiceEntry) : PickerVoice {
        override val key get() = entry.voice.name
        override val kind get() = VoiceKind.PHONE
        override val gender get() = entry.gender
    }
}

/** Everything the voice picker shows for one language. */
data class VoicePickerModel(
    val language: String,
    /** Online voices (empty with "Nur offline"), then the ones stored on the phone or ready to download. */
    val voices: List<PickerVoice>,
    /** The phone's own voices of the edition's country, shown behind "Stimmen des Handys". */
    val phone: List<PickerVoice.Phone>,
    /** The phone's voices of other countries, behind one more toggle. */
    val phoneElsewhere: List<PickerVoice.Phone>,
    /** The choice that is marked: the stored one when it can read, else [PickerVoice.Auto]. */
    val selected: PickerVoice,
    /** A voice was chosen that is gone (deleted, other engine): "Automatisch" reads until a new one is chosen. */
    val chosenMissing: Boolean,
    /** What reads the language right now (the first of [VoiceRoutes.plan]). */
    val reading: VoiceRoute,
    /** The entry of [reading] when the phone's engine reads with one of the listed voices. */
    val readingPhone: PickerVoice.Phone?,
    /** What "Automatisch" reads with right now, chosen or not. */
    val auto: VoiceRoute,
    val autoPhone: PickerVoice.Phone?,
    /** An online voice should read but cannot right now (no connection). */
    val onlineMissed: Boolean,
    /** Genders among the choices that can read now ("Am liebsten" only offers these). */
    val genders: Set<VoiceGender>,
) {
    val phoneCount: Int get() = phone.size + phoneElsewhere.size

    /** No voice at all can read the language. */
    val empty: Boolean get() = voices.none { it !is PickerVoice.Device || it.ready } && phoneCount == 0
}

/** Builds the picker of one language from the three kinds of voice. Pure. */
internal object VoicePicker {
    fun build(
        language: String,
        settings: ListenSettings,
        means: VoiceMeans,
        phoneVoices: List<VoiceInfo>,
        device: NeuralVoicesState,
        country: String?,
    ): VoicePickerModel {
        val online = if (settings.offlineOnly) emptyList() else OnlineVoiceCatalog.forLanguage(language).map(PickerVoice::Online)
        val stored = if (means.deviceVoices) {
            NeuralVoiceCatalog.forLanguage(language).map { PickerVoice.Device(it, device.statusOf(it)) }
        } else {
            emptyList()
        }
        val panel = VoiceCatalog.panel(phoneVoices, language, settings, country)
        val nearby = panel.nearby.map(PickerVoice::Phone)
        val elsewhere = panel.elsewhere.map(PickerVoice::Phone)

        val key = settings.voiceFor(language)
        val choosable = online + stored.filter { it.ready } + nearby + elsewhere
        // The engine names a voice "…-local" or "…-network": both mean the same choice.
        val chosen = key?.let { wanted ->
            choosable.firstOrNull { it.key == wanted }
                ?: (nearby + elsewhere).firstOrNull { VoiceCatalog.identity(it.entry.voice.name) == VoiceCatalog.identity(wanted) }
        }
        // An online voice that "Nur offline" hides is not gone: it comes back with the switch.
        val hidden = settings.offlineOnly && OnlineVoiceCatalog.find(language, OnlineVoiceIds.nameOf(key)) != null
        // A voice an earlier version offered and this one dropped (Kerstin, Thorsten medium): "Automatisch" takes over quietly.
        val retired = NeuralVoiceIds.idOf(key)?.let { id -> NeuralVoiceCatalog.forLanguage(language).none { it.id == id } } == true
        val plan = VoiceRoutes.plan(language, settings, means, country)
        val reading = plan.first
        fun phoneEntry(route: VoiceRoute): PickerVoice.Phone? = (route as? VoiceRoute.Phone)?.let {
            val name = it.voiceName ?: panel.auto.voice?.name
            (nearby + elsewhere).firstOrNull { entry -> name != null && VoiceCatalog.identity(entry.entry.voice.name) == VoiceCatalog.identity(name) }
        }
        val auto = VoiceRoutes.plan(language, settings.withVoice(language, null), means, country).first
        return VoicePickerModel(
            language = language,
            voices = online + stored,
            phone = nearby,
            phoneElsewhere = elsewhere,
            selected = chosen ?: PickerVoice.Auto,
            chosenMissing = key != null && chosen == null && !hidden && !retired,
            reading = reading,
            readingPhone = phoneEntry(reading),
            auto = auto,
            autoPhone = phoneEntry(auto),
            onlineMissed = plan.onlineMissed,
            genders = choosable.mapNotNull { it.gender }.toSet(),
        )
    }
}
