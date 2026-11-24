package com.cedrickgd.morgenbriefing.ui.settings

import com.cedrickgd.morgenbriefing.data.model.AppSettings
import com.cedrickgd.morgenbriefing.i18n.AppLanguage
import com.cedrickgd.morgenbriefing.i18n.RegionStrings
import com.cedrickgd.morgenbriefing.i18n.SettingsStrings
import com.cedrickgd.morgenbriefing.i18n.SourcesStrings
import com.cedrickgd.morgenbriefing.ui.shell.SettingsTarget

/*
 * The settings as categories (docs/DESIGN.md §7 "Einstellungen"): the page lists them, each one
 * opens a page of its own. Everything here is plain logic, so it is unit-tested.
 */

/** Keys of the cards a category page is built from (its lazy-list keys). */
internal object SettingsBlocks {
    const val TITLE = "title"
    const val LOADING = "loading"
    const val HERO = "hero"
    const val BRIEFING = "briefing"
    const val LANGUAGE = "language"
    const val LOCAL = "local"
    const val TOPICS = "topics"
    const val SOURCES = "sources"
    const val FEED = "feed"
    const val LISTEN = "listen"
    const val LOOK = "look"
    const val PLACES = "places"
    const val WEATHER_CARDS = "weather-cards"
    const val APP = "app"
    const val UPDATE = "update"
    const val LINKS = "links"
}

/**
 * One category of the settings and the cards of its page, top to bottom. The order of the
 * entries is not the order on the page: [SettingsGroups] decides that.
 */
internal enum class SettingsCategory(val blocks: List<String>) {
    /** The status of the morning notification, its time, switch and test. */
    BRIEFING(listOf(SettingsBlocks.HERO, SettingsBlocks.BRIEFING)),

    /** The two places, the day window and the blocks of the weather card on "Heute". */
    WEATHER(listOf(SettingsBlocks.PLACES, SettingsBlocks.WEATHER_CARDS)),

    /** The followed topics, their order, own topics. */
    TOPICS(listOf(SettingsBlocks.TOPICS)),

    /** The feeds behind each topic. */
    SOURCES(listOf(SettingsBlocks.SOURCES)),

    /** How the feed looks and how articles open. */
    FEED(listOf(SettingsBlocks.FEED)),

    /** Reading aloud: voice, speed, pitch. */
    LISTEN(listOf(SettingsBlocks.LISTEN)),

    /** App language, news region and language, local news. */
    LANGUAGE(listOf(SettingsBlocks.LANGUAGE, SettingsBlocks.LOCAL)),

    /** Light or dark, accent colour, effects. */
    LOOK(listOf(SettingsBlocks.LOOK)),

    /** Version, the updater, credits. */
    APP(listOf(SettingsBlocks.APP, SettingsBlocks.UPDATE, SettingsBlocks.LINKS)),
    ;

    companion object {
        /** The category a route names; null for a name this version does not know. */
        fun of(name: String): SettingsCategory? = entries.firstOrNull { it.name == name }
    }
}

/** Where a category page starts when a link leads into it. */
internal enum class SettingsFocus {
    /** "Wetter" with the picker for the home place open. */
    HOME_PLACE,

    /** "Wetter", scrolled to the switches of the weather blocks. */
    WEATHER_BLOCKS,
    ;

    companion object {
        fun of(name: String?): SettingsFocus? = entries.firstOrNull { it.name == name }
    }
}

/** The categories as the settings page lists them: one glass card per group. */
internal object SettingsGroups {
    val ALL: List<List<SettingsCategory>> = listOf(
        listOf(SettingsCategory.BRIEFING, SettingsCategory.WEATHER),
        listOf(SettingsCategory.TOPICS, SettingsCategory.SOURCES, SettingsCategory.FEED, SettingsCategory.LISTEN),
        listOf(SettingsCategory.LANGUAGE, SettingsCategory.LOOK),
        listOf(SettingsCategory.APP),
    )
}

/** Deep links ([SettingsTarget]) as the category page they open and where it starts. */
internal object SettingsLinks {
    fun destination(target: SettingsTarget): Pair<SettingsCategory, SettingsFocus?> = when (target) {
        SettingsTarget.HOME_PLACE -> SettingsCategory.WEATHER to SettingsFocus.HOME_PLACE
        SettingsTarget.TOPICS -> SettingsCategory.TOPICS to null
        SettingsTarget.SOURCES -> SettingsCategory.SOURCES to null
        SettingsTarget.WEATHER_BLOCKS -> SettingsCategory.WEATHER to SettingsFocus.WEATHER_BLOCKS
    }
}

/**
 * What the one line under a category's name needs besides the settings.
 *
 * @param briefing the status of the morning notification in a few words (the status card's title).
 * @param activeSources how many feeds are switched on over all topics.
 * @param installedVersion the app's version name.
 * @param updateVersion the version of an update that waits to be loaded, if any.
 */
internal data class SummaryFacts(
    val briefing: String,
    val activeSources: Int,
    val installedVersion: String,
    val updateVersion: String? = null,
)

/** Name and one-line summary of each category: the current values, never an explanation. "Vorlesen" lives with the strings of that section, so the caller passes it. */
internal object CategoryText {

    fun title(category: SettingsCategory, listenTitle: String, lang: AppLanguage): String {
        val s = SettingsStrings.of(lang)
        return when (category) {
            SettingsCategory.BRIEFING -> s.briefingTitle
            SettingsCategory.WEATHER -> s.weatherTitle
            SettingsCategory.TOPICS -> s.topicsTitle
            SettingsCategory.SOURCES -> s.sourcesTitle
            SettingsCategory.FEED -> s.feedTitle
            SettingsCategory.LISTEN -> listenTitle
            SettingsCategory.LANGUAGE -> s.languageTitle
            SettingsCategory.LOOK -> s.lookTitle
            SettingsCategory.APP -> s.appTitle
        }
    }

    fun summary(category: SettingsCategory, settings: AppSettings, facts: SummaryFacts, lang: AppLanguage): String {
        val s = SettingsStrings.of(lang)
        return when (category) {
            SettingsCategory.BRIEFING -> facts.briefing
            SettingsCategory.WEATHER -> {
                val window = DayWindow.label(settings.dayStartHour, settings.dayEndHour, lang)
                val places = listOf(settings.home.name, settings.day.name).filter { it.isNotBlank() }.distinct()
                (places + window).joinToString(SEPARATOR)
            }
            SettingsCategory.TOPICS -> SourcesStrings.of(lang).followingCount(FollowedTopics.followed(settings, lang).size)
            SettingsCategory.SOURCES -> SourcesStrings.of(lang).sourceCount(facts.activeSources)
            SettingsCategory.FEED -> s.feedSummary(settings.sectionSize, s.newsAge(settings.newsAge))
            SettingsCategory.LISTEN -> s.listenSummary
            SettingsCategory.LANGUAGE -> {
                val app = settings.uiLanguage?.nativeName ?: RegionStrings.of(lang).followPhone
                listOf(app, EditionLabels.country(settings.edition.country, lang)).joinToString(SEPARATOR)
            }
            SettingsCategory.LOOK -> listOf(s.themeMode(settings.themeMode), s.accentName(effectiveAccent(settings.accent))).joinToString(SEPARATOR)
            SettingsCategory.APP -> facts.updateVersion?.let(s::updateAvailable) ?: s.version(facts.installedVersion.removeSuffix("-debug"))
        }
    }

    private const val SEPARATOR = " · "
}
