package com.cedrickgd.morgenbriefing.ui.components

import com.cedrickgd.morgenbriefing.i18n.AppLanguage
import com.cedrickgd.morgenbriefing.i18n.ComponentStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ComponentStringsTest {

    private val de = ComponentStrings.of(AppLanguage.DE)
    private val en = ComponentStrings.of(AppLanguage.EN)

    @Test
    fun `hours and ranges for screen readers`() {
        assertEquals("10 Uhr 13°", de.chartPoint(10, "13°", null))
        assertEquals("11 Uhr 15°, Regen 60 Prozent", de.chartPoint(11, "15°", 60))
        assertEquals("3 pm 15°, rain 60 percent", en.chartPoint(15, "15°", 60))
        assertEquals("-2° bis 3°", de.tempRange("-2°", "3°"))
        assertEquals("de -2° à 3°", ComponentStrings.of(AppLanguage.FR).tempRange("-2°", "3°"))
    }

    @Test
    fun `the weather card's description and units`() {
        assertEquals("Outside in Bad Düben: 9°, feels like 8°, fog", en.outsideDescription("Bad Düben", "9°", "8°", "fog"))
        assertEquals("Vor der Tür in Bad Düben: 9°, gefühlt 8°, Nebel", de.outsideDescription("Bad Düben", "9°", "8°", "Nebel"))
        assertEquals("13 km/h", de.kmh(13))
        assertEquals("1,5 km", ComponentStrings.of(AppLanguage.IT).km("1,5"))
    }

    @Test
    fun `every language has every text`() {
        for (lang in AppLanguage.entries) {
            val s = ComponentStrings.of(lang)
            val texts = listOf(
                s.nowLabel, s.today, s.feelsLabel, s.windLabel, s.humidityLabel, s.uvLabel, s.visibilityLabel,
                s.sunriseLabel, s.sunsetLabel, s.rainChance(40), s.tempRange("1°", "2°"),
                s.clothingTitle, s.farewell, s.loadingBriefing,
                s.details, s.showDetails, s.hideDetails, s.expanded, s.collapsed, s.errorDetailsClip, s.detailsCopied,
                s.copy, s.linkCannotOpen, s.shareChooser, s.shareUnavailable, s.noBrowser,
            )
            texts.forEach { assertTrue("$lang: \"$it\"", it.isNotBlank() && it == it.trim()) }
            // No em dash in any text of the card.
            texts.forEach { assertFalse("$lang: \"$it\"", it.contains('—')) }
        }
        // German keeps today's wording.
        assertEquals("Dein Briefing wird geladen", de.loadingBriefing)
        assertEquals("Bis später", de.farewell)
        assertEquals("Meldung teilen", de.shareChooser)
        assertEquals("Anziehen", de.clothingTitle)
    }

    @Test
    fun `the tile labels of another language carry no German`() {
        for (lang in AppLanguage.entries - AppLanguage.DE) {
            val s = ComponentStrings.of(lang)
            listOf(s.sunriseLabel, s.sunsetLabel, s.humidityLabel, s.feelsLabel, s.today, s.nowLabel).forEach {
                assertFalse("$lang: $it", it in setOf("Aufgang", "Untergang", "Luftfeuchte", "Gefühlt", "Heute", "Jetzt"))
            }
        }
    }
}
