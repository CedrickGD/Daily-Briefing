package com.cedrickgd.morgenbriefing.ui.components

import com.cedrickgd.morgenbriefing.data.model.DayOutlook
import com.cedrickgd.morgenbriefing.domain.DayRow
import com.cedrickgd.morgenbriefing.domain.HourColumn
import com.cedrickgd.morgenbriefing.domain.WeatherFixtures
import com.cedrickgd.morgenbriefing.i18n.AppLanguage
import com.cedrickgd.morgenbriefing.i18n.ComponentStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

/** The words of the expanded weather card: the hourly strip, the list of days and the detail tiles. */
class WeatherCardTextsTest {

    private fun column(time: String, isNow: Boolean = false, newDay: String? = null, pop: Int = 0, temp: Double = 3.0) =
        HourColumn(
            time = LocalDateTime.parse(time),
            temp = temp,
            code = 3,
            isDay = false,
            pop = pop,
            isNow = isNow,
            newDay = newDay?.let(LocalDate::parse),
        )

    // --- hourly strip --------------------------------------------------------------------------

    @Test
    fun `a column is headed by now, the weekday of a new day, or the hour`() {
        assertEquals("Jetzt", columnLabel(column("2026-11-27T17:00", isNow = true), AppLanguage.DE))
        assertEquals("18:00", columnLabel(column("2026-11-27T18:00"), AppLanguage.DE))
        assertEquals("06:00", columnLabel(column("2026-11-28T06:00"), AppLanguage.FR))
        assertEquals("6 pm", columnLabel(column("2026-11-27T18:00"), AppLanguage.EN).lowercase())
        // 2026-11-28 is a Saturday.
        val midnight = column("2026-11-28T00:00", newDay = "2026-11-28")
        assertTrue(columnLabel(midnight, AppLanguage.DE).startsWith("Sa"))
        assertTrue(columnLabel(midnight, AppLanguage.EN).startsWith("Sat"))
        // "Now" wins over the weekday when a stale strip starts on another day.
        assertEquals("Now", columnLabel(column("2026-11-28T00:00", isNow = true, newDay = "2026-11-28"), AppLanguage.EN))
    }

    @Test
    fun `a screen reader hears a column as one sentence`() {
        assertEquals("Jetzt 3°, bedeckt", columnSpoken(column("2026-11-27T17:00", isNow = true), AppLanguage.DE))
        assertEquals("18 Uhr 3°, Regen 40 Prozent, bedeckt", columnSpoken(column("2026-11-27T18:00", pop = 40), AppLanguage.DE))
        assertEquals(
            "Samstag, 0 Uhr 3°, bedeckt",
            columnSpoken(column("2026-11-28T00:00", newDay = "2026-11-28"), AppLanguage.DE),
        )
        assertEquals("Now -1°, rain 20 percent, overcast", columnSpoken(column("2026-11-27T17:00", isNow = true, pop = 20, temp = -1.0), AppLanguage.EN))
    }

    // --- days ----------------------------------------------------------------------------------

    private fun row(date: String, isToday: Boolean = false, pop: Int = 0) = DayRow(
        date = LocalDate.parse(date),
        isToday = isToday,
        code = 3,
        minTemp = -2.0,
        maxTemp = 3.0,
        maxPop = pop,
        barStart = 0f,
        barEnd = 1f,
    )

    @Test
    fun `the first row is today, the others their weekday`() {
        assertEquals("Heute", dayLabel(row("2026-11-27", isToday = true), AppLanguage.DE))
        assertEquals("Oggi", dayLabel(row("2026-11-27", isToday = true), AppLanguage.IT))
        assertTrue(dayLabel(row("2026-11-29"), AppLanguage.DE).startsWith("So"))
        assertTrue(dayLabel(row("2026-11-29"), AppLanguage.EN).startsWith("Sun"))
    }

    @Test
    fun `a screen reader hears a day with its range, and rain only when there is some`() {
        assertEquals("Heute, bedeckt, -2° bis 3°", daySpoken(row("2026-11-27", isToday = true), AppLanguage.DE))
        assertEquals("Sonntag, bedeckt, -2° bis 3°, Regen 40 Prozent", daySpoken(row("2026-11-29", pop = 40), AppLanguage.DE))
        assertEquals("Sunday, overcast, -2° to 3°, rain 40 percent", daySpoken(row("2026-11-29", pop = 40), AppLanguage.EN))
    }

    // --- tiles ---------------------------------------------------------------------------------

    private val foggy = WeatherFixtures.foggyAutumn

    private fun sun(now: String, lang: AppLanguage, sunrise: String = "07:18", sunset: String = "18:42", tomorrow: String = "07:20") =
        sunTile(
            foggy.home.copy(
                current = foggy.home.current.copy(time = "2026-10-06T$now"),
                sunrise = sunrise,
                sunset = sunset,
                sunriseTomorrow = tomorrow,
            ),
            ComponentStrings.of(lang),
        )

    private fun DetailTile?.words() = this?.let { Triple(it.kind, it.label, it.value) }

    @Test
    fun `the sun tile names the next turn of the sun`() {
        assertEquals(Triple(DetailKind.SUNRISE, "Aufgang", "07:18"), sun("05:30", AppLanguage.DE).words())
        assertEquals(Triple(DetailKind.SUNSET, "Untergang", "18:42"), sun("12:00", AppLanguage.DE).words())
        // After sunset: tomorrow's sunrise, never a sunset that is hours past.
        assertEquals(Triple(DetailKind.SUNRISE, "Sunrise", "07:20"), sun("19:00", AppLanguage.EN).words())
        assertEquals(Triple(DetailKind.SUNSET, "Tramonto", "18:42"), sun("12:00", AppLanguage.IT).words())
        assertNull(sun("12:00", AppLanguage.EN, sunrise = "", sunset = "", tomorrow = ""))
    }

    @Test
    fun `the sun's arc shows where it stands, and nothing while it is down`() {
        // 07:18 to 18:42 is 11.4 hours; at 13:00 the sun has come exactly half of it.
        val noon = sun("13:00", AppLanguage.DE)?.gauge as TileGauge.Sun
        assertEquals(0.5f, noon.progress!!, 0.001f)
        assertNull((sun("05:30", AppLanguage.DE)?.gauge as TileGauge.Sun).progress)
        assertNull((sun("19:00", AppLanguage.DE)?.gauge as TileGauge.Sun).progress)
    }

    @Test
    fun `felt says how far it is from measured, and the wind names its gusts only when they are stronger`() {
        val tiles = detailTiles(foggy, AppLanguage.DE)
        val feels = tiles.first { it.kind == DetailKind.FEELS }
        // The fixture measures 9° and feels 8°.
        assertEquals("1° kälter", feels.value)
        val marks = feels.gauge as TileGauge.Feels
        assertTrue(marks.felt < marks.measured)

        val calm = foggy.copy(home = foggy.home.copy(current = foggy.home.current.copy(windKmh = 12.0, gustKmh = 12.0)))
        assertNull(detailTiles(calm, AppLanguage.DE).first { it.kind == DetailKind.WIND }.note)
        val gusty = foggy.copy(home = foggy.home.copy(current = foggy.home.current.copy(windKmh = 12.0, gustKmh = 31.6)))
        val wind = detailTiles(gusty, AppLanguage.DE).first { it.kind == DetailKind.WIND }
        assertEquals("Böen 32 km/h".keepUnits(), wind.note)
        assertEquals("Wind, 12 km/h, Böen 32 km/h".keepUnits(), wind.spoken)
    }

    @Test
    fun `the UV tile names its band in every language`() {
        val clear = foggy.copy(
            home = foggy.home.copy(
                current = foggy.home.current.copy(visibilityM = 24_000.0),
                days = listOf(DayOutlook("2026-10-06", 0, 6.0, 18.0, uvMax = 6.4)),
            ),
        )
        assertEquals("hoch", detailTiles(clear, AppLanguage.DE).first { it.kind == DetailKind.UV }.note)
        for (lang in AppLanguage.entries) {
            assertEquals(5, ComponentStrings.of(lang).uvBands.size)
            assertTrue(ComponentStrings.of(lang).uvBands.none { it.isBlank() || '—' in it })
            for (d in listOf(-3, 0, 4)) assertFalse("$lang $d", '—' in ComponentStrings.of(lang).feelsDelta(d))
        }
    }

    @Test
    fun `the tiles follow the grid's order`() {
        val tiles = detailTiles(foggy, AppLanguage.DE)
        assertEquals(
            listOf(DetailKind.FEELS, DetailKind.RAIN, DetailKind.WIND, DetailKind.HUMIDITY, DetailKind.VISIBILITY, DetailKind.SUNRISE),
            tiles.map { it.kind },
        )
        assertEquals(listOf("1° kälter", "0 %", "4 km/h", "97 %", "1,1 km", "07:18"), tiles.map { it.value })
        assertEquals("Gefühlt", tiles.first().label)
    }

    @Test
    fun `with a clear view the day's UV index takes the visibility's place`() {
        val clear = foggy.copy(home = foggy.home.copy(current = foggy.home.current.copy(visibilityM = 24_000.0)))
        val window = detailTiles(clear, AppLanguage.DE).first { it.kind == DetailKind.UV }
        // 3.5 from the day window, rounded.
        assertEquals("4", window.value)

        val listed = clear.copy(home = clear.home.copy(days = listOf(DayOutlook("2026-10-06", 45, 6.0, 18.0, uvMax = 1.2))))
        assertEquals("1", detailTiles(listed, AppLanguage.EN).first { it.kind == DetailKind.UV }.value)
        assertFalse(detailTiles(listed, AppLanguage.EN).any { it.kind == DetailKind.VISIBILITY })
    }

    @Test
    fun `snow gets its own word and no reading is left without a label in any language`() {
        val snowy = foggy.copy(home = foggy.home.copy(current = foggy.home.current.copy(code = 73)))
        assertEquals(DetailKind.SNOW, detailTiles(snowy, AppLanguage.DE)[1].kind)
        for (lang in AppLanguage.entries) {
            detailTiles(foggy, lang).forEach { tile ->
                assertTrue("$lang: $tile", tile.label.isNotBlank() && tile.value.isNotBlank())
            }
        }
    }
}
