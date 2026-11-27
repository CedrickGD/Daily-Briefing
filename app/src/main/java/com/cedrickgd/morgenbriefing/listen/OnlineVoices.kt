package com.cedrickgd.morgenbriefing.listen

import java.util.Locale

/** An online voice is stored in `ListenSettings.voices` as "online:<short name>", next to the other kinds. */
internal object OnlineVoiceIds {
    const val PREFIX = "online:"

    fun choice(shortName: String): String = PREFIX + shortName

    /** The short name of a stored choice; null for any other kind of voice, automatic or garbage. */
    fun nameOf(stored: String?): String? = stored?.takeIf { it.startsWith(PREFIX) }?.removePrefix(PREFIX)?.takeIf { it.isNotBlank() }
}

/** One voice of Microsoft Edge's "Read Aloud" service, as the app offers it for one language. */
data class OnlineVoice(
    /** The service's name: "de-DE-TanjaNeural". */
    val shortName: String,
    /** The language it reads (ISO 639-1). */
    val language: String,
    /** The first name the service gives the voice ("Tanja"). */
    val name: String,
    /** From the service's own voice list (`Gender`), never guessed. */
    val gender: VoiceGender,
) {
    /** ISO 3166-1 of the voice's locale ("DE", from its name). */
    val country: String get() = shortName.split('-').getOrElse(1) { "" }
}

/**
 * The online voices on offer: a few per language, picked from the service's voice list as read on
 * 2026-11-24 (318 voices; `OnlineVoiceLiveTest` compares names and genders with the live list and
 * lets every voice speak). The first voice of a language is the one "Automatisch" reads with.
 *
 * Left out on purpose: the service's "Multilingual" voices (Ava, Andrew, Vivienne, Rémy, Giuseppe
 * and the like). Measured on the same day they needed 3 to 6 seconds for the first sound and
 * produced audio at 0.8 to 1.3 times real time, where the voices below manage 2 to 9 times: a
 * reading with them stalls between sentences.
 */
internal object OnlineVoiceCatalog {
    private val F = VoiceGender.FEMALE
    private val M = VoiceGender.MALE

    val ALL: List<OnlineVoice> = listOf(
        OnlineVoice("de-DE-TanjaNeural", "de", "Tanja", F),
        OnlineVoice("de-DE-ChristophNeural", "de", "Christoph", M),
        OnlineVoice("de-AT-IngridNeural", "de", "Ingrid", F),
        OnlineVoice("de-AT-JonasNeural", "de", "Jonas", M),

        OnlineVoice("en-US-AvaNeural", "en", "Ava", F),
        OnlineVoice("en-US-AndrewNeural", "en", "Andrew", M),
        OnlineVoice("en-GB-SoniaNeural", "en", "Sonia", F),
        OnlineVoice("en-GB-RyanNeural", "en", "Ryan", M),

        OnlineVoice("fr-FR-DeniseNeural", "fr", "Denise", F),
        OnlineVoice("fr-FR-HenriNeural", "fr", "Henri", M),

        OnlineVoice("es-ES-XimenaNeural", "es", "Ximena", F),
        OnlineVoice("es-ES-AlvaroNeural", "es", "Álvaro", M),
        OnlineVoice("es-ES-ElviraNeural", "es", "Elvira", F),

        OnlineVoice("it-IT-IsabellaNeural", "it", "Isabella", F),
        OnlineVoice("it-IT-DiegoNeural", "it", "Diego", M),
        OnlineVoice("it-IT-ElsaNeural", "it", "Elsa", F),

        // The other news languages: the service's two voices each.
        OnlineVoice("nl-NL-ColetteNeural", "nl", "Colette", F),
        OnlineVoice("nl-NL-MaartenNeural", "nl", "Maarten", M),
        OnlineVoice("pl-PL-ZofiaNeural", "pl", "Zofia", F),
        OnlineVoice("pl-PL-MarekNeural", "pl", "Marek", M),
        OnlineVoice("pt-PT-RaquelNeural", "pt", "Raquel", F),
        OnlineVoice("pt-PT-DuarteNeural", "pt", "Duarte", M),
        OnlineVoice("sv-SE-SofieNeural", "sv", "Sofie", F),
        OnlineVoice("sv-SE-MattiasNeural", "sv", "Mattias", M),
        OnlineVoice("tr-TR-EmelNeural", "tr", "Emel", F),
        OnlineVoice("tr-TR-AhmetNeural", "tr", "Ahmet", M),
        OnlineVoice("ja-JP-NanamiNeural", "ja", "Nanami", F),
        OnlineVoice("ja-JP-KeitaNeural", "ja", "Keita", M),
    )

    fun forLanguage(language: String): List<OnlineVoice> = ALL.filter { it.language == language.lowercase(Locale.ROOT) }

    /** The voice [shortName] as offered for [language]; null when the app does not offer that pair. */
    fun find(language: String, shortName: String?): OnlineVoice? =
        shortName?.let { wanted -> forLanguage(language).firstOrNull { it.shortName == wanted } }

    /**
     * The voice "Automatisch" reads [language] with: of the preferred [gender] when one is set,
     * from [country] (the news edition's) when the language has voices of several countries, else
     * the first listed.
     */
    fun default(language: String, gender: VoiceGender? = null, country: String? = null): OnlineVoice? {
        val voices = forLanguage(language)
        val fitting = voices.filter { gender == null || it.gender == gender }.ifEmpty { voices }
        return fitting.firstOrNull { it.country == country } ?: fitting.firstOrNull()
    }
}
