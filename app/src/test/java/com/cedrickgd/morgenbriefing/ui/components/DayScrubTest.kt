package com.cedrickgd.morgenbriefing.ui.components

import com.cedrickgd.morgenbriefing.domain.WeatherFixtures
import com.cedrickgd.morgenbriefing.i18n.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DayScrubTest {

    @Test
    fun `a drag picks hours and ticks once per new hour`() {
        val scrub = DayScrubState(9)
        assertNull(scrub.picked)
        assertFalse(scrub.returns)

        assertTrue(scrub.drag(3))
        // Still on the same hour: no second tick.
        assertFalse(scrub.drag(3))
        assertTrue(scrub.drag(4))
        assertEquals(4, scrub.picked)
        // While the finger is down the hour stays.
        assertTrue(scrub.dragging)
        assertFalse(scrub.returns)
    }

    @Test
    fun `after the finger lifts the hour may go back to rest`() {
        val scrub = DayScrubState(9)
        scrub.drag(6)
        scrub.release()
        assertEquals(6, scrub.picked)
        assertTrue(scrub.returns)
        scrub.rest()
        assertNull(scrub.picked)
        assertFalse(scrub.returns)
    }

    @Test
    fun `a tap picks an hour that goes back like a drag`() {
        val scrub = DayScrubState(9)
        assertTrue(scrub.tap(2))
        assertEquals(2, scrub.picked)
        assertTrue(scrub.returns)
        assertFalse(scrub.tap(2))
    }

    @Test
    fun `hours outside the window clamp to its ends`() {
        val scrub = DayScrubState(9)
        scrub.drag(-4)
        assertEquals(0, scrub.picked)
        scrub.drag(40)
        assertEquals(8, scrub.picked)
    }

    @Test
    fun `an hour chosen with a screen reader stays`() {
        val scrub = DayScrubState(9)
        assertTrue(scrub.choose(5))
        assertTrue(scrub.held)
        assertFalse(scrub.returns)
        // The next touch takes over and lets it return again.
        scrub.tap(1)
        assertFalse(scrub.held)
        assertTrue(scrub.returns)
    }

    @Test
    fun `keys step from the hour that is shown`() {
        val scrub = DayScrubState(9)
        // Nothing picked: the step starts at the resting hour.
        assertTrue(scrub.step(1, rest = 3))
        assertEquals(4, scrub.picked)
        scrub.step(-1, rest = 3)
        scrub.step(-1, rest = 3)
        assertEquals(2, scrub.picked)
        // At the end of the window a step changes nothing.
        scrub.choose(8)
        assertFalse(scrub.step(1, rest = 3))
        assertEquals(8, scrub.picked)
    }

    @Test
    fun `the readout takes two detail lines on a narrow screen or with a large font`() {
        assertEquals(1, readoutDetailLines(screenWidthDp = 412, fontScale = 1f))
        assertEquals(1, readoutDetailLines(screenWidthDp = 360, fontScale = 1.15f))
        assertEquals(2, readoutDetailLines(screenWidthDp = 320, fontScale = 1f))
        assertEquals(2, readoutDetailLines(screenWidthDp = 412, fontScale = 1.3f))
    }

    @Test
    fun `the readout names rain and wind of the hour in every language`() {
        val rainy = WeatherFixtures.rainyWindy.day.hours
        val hour = rainy.first()
        val detail = hourDetail(hour, rainy, AppLanguage.DE)
        assertTrue(detail, detail.startsWith("Regen ${hour.pop} %"))
        assertTrue(detail, detail.endsWith(" km/h"))
        // A dry hour of a dry window still says how unlikely rain is.
        val dry = WeatherFixtures.foggyAutumn.day.hours
        assertTrue(hourDetail(dry.first(), dry, AppLanguage.DE).startsWith("Regen 0 %"))
        for (lang in AppLanguage.entries) {
            for (snapshot in WeatherFixtures.allNamed.values) {
                val hours = snapshot.day.hours
                assertTrue(hourDetail(hours.first(), hours, lang).contains(" · "))
            }
        }
    }

    @Test
    fun `a screen reader hears the hour, its temperature, the weather and the wind`() {
        val hour = WeatherFixtures.foggyAutumn.day.hours.first()
        val spoken = hourSpoken(hour, AppLanguage.DE)
        assertTrue(spoken, spoken.startsWith("10 Uhr 13°, "))
        assertTrue(spoken, spoken.endsWith("Wind 8 km/h"))
        val wet = WeatherFixtures.rainyWindy.day.hours.first { it.pop >= 30 }
        assertTrue(hourSpoken(wet, AppLanguage.DE).contains("Regen ${wet.pop} Prozent"))
        assertTrue(hourSpoken(wet, AppLanguage.EN).contains("rain ${wet.pop} percent"))
    }
}
