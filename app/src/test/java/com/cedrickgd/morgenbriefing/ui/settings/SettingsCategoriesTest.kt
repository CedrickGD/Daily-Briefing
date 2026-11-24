package com.cedrickgd.morgenbriefing.ui.settings

import com.cedrickgd.morgenbriefing.data.model.AccentId
import com.cedrickgd.morgenbriefing.data.model.AppSettings
import com.cedrickgd.morgenbriefing.data.model.NewsAge
import com.cedrickgd.morgenbriefing.data.model.NewsEdition
import com.cedrickgd.morgenbriefing.data.model.Place
import com.cedrickgd.morgenbriefing.data.model.ThemeMode
import com.cedrickgd.morgenbriefing.i18n.AppLanguage
import com.cedrickgd.morgenbriefing.ui.nav.MainRoute
import com.cedrickgd.morgenbriefing.ui.nav.SettingsRoute
import com.cedrickgd.morgenbriefing.ui.shell.NavPlan
import com.cedrickgd.morgenbriefing.ui.shell.SettingsTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsCategoriesTest {

    private val leipzig = Place("Leipzig", 51.3397, 12.3731, "Sachsen, Deutschland", "DE")
    private val settings = AppSettings(
        edition = NewsEdition.GERMANY,
        followed = listOf("top", "wirtschaft", "ki"),
        home = leipzig,
        day = leipzig,
        dayStartHour = 10,
        dayEndHour = 18,
        sectionSize = 5,
        newsAge = NewsAge.TWO_DAYS,
        themeMode = ThemeMode.DARK,
        accent = AccentId.OZEAN,
    )
    private val facts = SummaryFacts(briefing = "Alles bereit für morgen, 06:30", activeSources = 12, installedVersion = "3.6.0-debug")

    @Test
    fun `the settings page lists every category once`() {
        val listed = SettingsGroups.ALL.flatten()
        assertEquals(SettingsCategory.entries.size, listed.size)
        assertEquals(SettingsCategory.entries.toSet(), listed.toSet())
        assertTrue(SettingsGroups.ALL.none { it.isEmpty() })
        assertEquals(SettingsCategory.BRIEFING, listed.first())
        assertEquals(SettingsCategory.APP, listed.last())
    }

    @Test
    fun `every card belongs to exactly one category`() {
        val blocks = SettingsCategory.entries.flatMap { it.blocks }
        assertEquals(blocks.size, blocks.toSet().size)
        assertTrue(SettingsCategory.entries.none { it.blocks.isEmpty() })
        // The two keys every page has itself are no cards.
        assertFalse(SettingsBlocks.TITLE in blocks)
        assertFalse(SettingsBlocks.LOADING in blocks)
        assertEquals(listOf(SettingsBlocks.PLACES, SettingsBlocks.WEATHER_CARDS), SettingsCategory.WEATHER.blocks)
    }

    @Test
    fun `a route names its category and focus, and an unknown name is no category`() {
        for (category in SettingsCategory.entries) assertEquals(category, SettingsCategory.of(category.name))
        for (focus in SettingsFocus.entries) assertEquals(focus, SettingsFocus.of(focus.name))
        assertNull(SettingsCategory.of("NOPE"))
        assertNull(SettingsFocus.of(null))
        assertNull(SettingsFocus.of(""))
    }

    @Test
    fun `links land on the page that holds their setting`() {
        assertEquals(SettingsCategory.WEATHER to SettingsFocus.WEATHER_BLOCKS, SettingsLinks.destination(SettingsTarget.WEATHER_BLOCKS))
        assertEquals(SettingsCategory.WEATHER to SettingsFocus.HOME_PLACE, SettingsLinks.destination(SettingsTarget.HOME_PLACE))
        assertEquals(SettingsCategory.TOPICS to null, SettingsLinks.destination(SettingsTarget.TOPICS))
        assertEquals(SettingsCategory.SOURCES to null, SettingsLinks.destination(SettingsTarget.SOURCES))
        // The spot a link focuses is a card of the page it opens.
        for (target in SettingsTarget.entries) {
            val (category, focus) = SettingsLinks.destination(target)
            if (focus == SettingsFocus.WEATHER_BLOCKS) assertTrue(SettingsBlocks.WEATHER_CARDS in category.blocks)
            if (focus == SettingsFocus.HOME_PLACE) assertTrue(SettingsBlocks.PLACES in category.blocks)
        }
    }

    @Test
    fun `category pages replace each other instead of stacking`() {
        val weather = SettingsRoute(SettingsCategory.WEATHER.name)
        val focused = SettingsRoute(SettingsCategory.WEATHER.name, SettingsFocus.WEATHER_BLOCKS.name)
        assertEquals(NavPlan.PUSH, NavPlan.of(top = MainRoute, sameKindBelow = null, target = weather))
        assertEquals(NavPlan.IGNORE, NavPlan.of(top = weather, sameKindBelow = weather, target = weather))
        assertEquals(NavPlan.PUSH, NavPlan.of(top = weather, sameKindBelow = weather, target = SettingsRoute(SettingsCategory.FEED.name)))
        // The same page with a focus is a new request: the link scrolls even if the page is open.
        assertEquals(NavPlan.PUSH, NavPlan.of(top = weather, sameKindBelow = weather, target = focused))
    }

    @Test
    fun `the line under a category shows its current values in German`() {
        fun line(category: SettingsCategory, s: AppSettings = settings, f: SummaryFacts = facts) = CategoryText.summary(category, s, f, AppLanguage.DE)
        assertEquals("Alles bereit für morgen, 06:30", line(SettingsCategory.BRIEFING))
        assertEquals("Leipzig · 10–18 Uhr", line(SettingsCategory.WEATHER))
        assertEquals("Du folgst 3 Themen", line(SettingsCategory.TOPICS))
        assertEquals("12 Quellen", line(SettingsCategory.SOURCES))
        assertEquals("5 pro Thema · 2 Tage", line(SettingsCategory.FEED))
        assertEquals("Stimme, Tempo, Tonhöhe", line(SettingsCategory.LISTEN))
        assertEquals("Wie das Handy · Deutschland", line(SettingsCategory.LANGUAGE))
        assertEquals("Dunkel · Ozean", line(SettingsCategory.LOOK))
        assertEquals("Version 3.6.0", line(SettingsCategory.APP))

        val berlin = Place("Berlin", 52.52, 13.405, "Deutschland", "DE")
        assertEquals("Leipzig · Berlin · 10–18 Uhr", line(SettingsCategory.WEATHER, settings.copy(day = berlin)))
        assertEquals("English · Deutschland", line(SettingsCategory.LANGUAGE, settings.copy(uiLanguage = AppLanguage.EN)))
        assertEquals("Version 3.7.0 ist da", line(SettingsCategory.APP, f = facts.copy(updateVersion = "3.7.0")))
    }

    @Test
    fun `every category has a name and a short line in every language`() {
        for (lang in AppLanguage.entries) {
            val titles = SettingsCategory.entries.map { CategoryText.title(it, "Vorlesen", lang) }
            assertEquals("$lang names are distinct", titles.size, titles.toSet().size)
            for (category in SettingsCategory.entries) {
                val title = CategoryText.title(category, "Vorlesen", lang)
                val summary = CategoryText.summary(category, settings, facts, lang)
                assertTrue("$lang $category title", title.isNotBlank() && title.length <= 28)
                assertTrue("$lang $category \"$summary\"", summary.isNotBlank() && summary.length <= 60 && summary.trim() == summary)
                assertFalse("$lang $category has a long dash", '—' in summary || '—' in title)
            }
        }
        assertEquals("Wetter", CategoryText.title(SettingsCategory.WEATHER, "Vorlesen", AppLanguage.DE))
        assertEquals("Feed & Lesen", CategoryText.title(SettingsCategory.FEED, "Vorlesen", AppLanguage.DE))
        assertEquals("Über & Updates", CategoryText.title(SettingsCategory.APP, "Vorlesen", AppLanguage.DE))
        assertEquals("Vorlesen", CategoryText.title(SettingsCategory.LISTEN, "Vorlesen", AppLanguage.DE))
    }
}
