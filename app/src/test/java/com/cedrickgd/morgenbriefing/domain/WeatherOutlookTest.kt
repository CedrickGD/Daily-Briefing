package com.cedrickgd.morgenbriefing.domain

import com.cedrickgd.morgenbriefing.data.model.DayOutlook
import com.cedrickgd.morgenbriefing.data.model.HourPoint
import com.cedrickgd.morgenbriefing.data.model.Place
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class WeatherOutlookTest {

    /** 30 hours from 2026-11-27 17:00 on: -1° rising by 0.1° an hour, rain from the tenth hour on. */
    private val hourly: List<HourPoint> = (0 until 30).map { i ->
        val time = LocalDateTime.parse("2026-11-27T17:00").plusHours(i.toLong())
        WeatherFixtures.hour(
            time = time.toString(),
            temp = -1.0 + i * 0.1,
            feels = -4.0,
            pop = if (i >= 10) 40 else 0,
            code = 3,
            isDay = time.hour in 8..15,
        )
    }

    private val current = WeatherFixtures.frostyWinter.home.current.copy(time = "2026-11-27T17:45", temp = -3.0, code = 71)

    private fun at(iso: String) = LocalDateTime.parse(iso)

    // --- hours ---------------------------------------------------------------------------------

    @Test
    fun `the strip starts at the running hour and shows a day`() {
        val columns = WeatherOutlook.hourColumns(hourly, current = null, now = at("2026-11-27T17:45"))
        assertEquals(24, columns.size)
        assertEquals(at("2026-11-27T17:00"), columns.first().time)
        assertEquals(at("2026-11-28T16:00"), columns.last().time)
        assertTrue(columns.first().isNow)
        assertEquals(1, columns.count { it.isNow })
    }

    @Test
    fun `the day change is marked once, on the first hour after midnight`() {
        val columns = WeatherOutlook.hourColumns(hourly, current = null, now = at("2026-11-27T17:45"))
        val marked = columns.filter { it.newDay != null }
        assertEquals(1, marked.size)
        assertEquals(0, marked.single().hour)
        assertEquals(LocalDate.parse("2026-11-28"), marked.single().newDay)
        assertNull(columns.first().newDay)
    }

    @Test
    fun `hours that have passed since the snapshot drop out`() {
        val columns = WeatherOutlook.hourColumns(hourly, current = null, now = at("2026-11-27T20:10"))
        assertEquals(at("2026-11-27T20:00"), columns.first().time)
        assertTrue(columns.first().isNow)
        assertEquals(24, columns.size)
    }

    @Test
    fun `the running hour shows the current reading, later hours the forecast`() {
        val columns = WeatherOutlook.hourColumns(hourly, current, at("2026-11-27T17:50"))
        assertEquals(-3.0, columns[0].temp, 0.0)
        assertEquals(71, columns[0].code)
        assertEquals(-0.9, columns[1].temp, 1e-9)
        assertEquals(3, columns[1].code)
    }

    @Test
    fun `a reading from an earlier hour does not replace the forecast`() {
        val columns = WeatherOutlook.hourColumns(hourly, current, at("2026-11-27T19:05"))
        assertTrue(columns.first().isNow)
        assertEquals(-0.8, columns.first().temp, 1e-9)
    }

    @Test
    fun `a snapshot whose hours are over is shown whole, without a now`() {
        val columns = WeatherOutlook.hourColumns(hourly.take(6), current, at("2026-11-29T09:00"))
        assertEquals(6, columns.size)
        assertFalse(columns.any { it.isNow })
        // Its first hour is not today's: the day it belongs to is named.
        assertEquals(LocalDate.parse("2026-11-27"), columns.first().newDay)
    }

    @Test
    fun `hours without a readable time are left out and the rest is sorted`() {
        val odd = listOf(hourly[2], hourly[0].copy(time = "soon"), hourly[1], hourly[0])
        val columns = WeatherOutlook.hourColumns(odd, current = null, now = at("2026-11-27T17:00"))
        assertEquals(listOf(17, 18, 19), columns.map { it.hour })
    }

    @Test
    fun `rain stays inside 0 to 100 and nothing in means nothing out`() {
        val columns = WeatherOutlook.hourColumns(listOf(hourly[0].copy(pop = 140), hourly[1].copy(pop = -5)), null, at("2026-11-27T17:00"))
        assertEquals(listOf(100, 0), columns.map { it.pop })
        assertTrue(WeatherOutlook.hourColumns(emptyList(), current, at("2026-11-27T17:00")).isEmpty())
    }

    // --- curve ---------------------------------------------------------------------------------

    @Test
    fun `a flat day draws a level line through the middle of the band`() {
        val levels = WeatherOutlook.curveLevels(listOf(0.0, 0.0, 0.0))
        levels.forEach { assertEquals(0.5f, it, 1e-6f) }
    }

    @Test
    fun `a mild day keeps to the middle instead of filling the band`() {
        // 1° of swing in a band of 8°: an eighth of its height, centred.
        val levels = WeatherOutlook.curveLevels(listOf(-1.0, -0.5, 0.0))
        assertEquals(0.4375f, levels.first(), 1e-6f)
        assertEquals(0.5f, levels[1], 1e-6f)
        assertEquals(0.5625f, levels.last(), 1e-6f)
    }

    @Test
    fun `a day with a wide range uses the whole band`() {
        val levels = WeatherOutlook.curveLevels(listOf(2.0, 8.0, 14.0, 20.0))
        assertEquals(0f, levels.first(), 1e-6f)
        assertEquals(1f, levels.last(), 1e-6f)
        assertTrue(levels.toList() == levels.sorted())
    }

    @Test
    fun `the minimum range can be set and no temperatures give no levels`() {
        val levels = WeatherOutlook.curveLevels(listOf(10.0, 12.0), minRange = 4.0)
        assertEquals(0.25f, levels[0], 1e-6f)
        assertEquals(0.75f, levels[1], 1e-6f)
        assertEquals(0, WeatherOutlook.curveLevels(emptyList()).size)
    }

    // --- days ----------------------------------------------------------------------------------

    private val days = listOf(
        DayOutlook("2026-11-26", code = 0, minTemp = 1.0, maxTemp = 5.0),
        DayOutlook("2026-11-27", code = 3, minTemp = -2.0, maxTemp = 0.0),
        DayOutlook("2026-11-28", code = 3, minTemp = -3.0, maxTemp = 0.0, maxPop = 0),
        DayOutlook("2026-11-29", code = 61, minTemp = -4.0, maxTemp = 0.0, maxPop = 11),
        DayOutlook("2026-11-30", code = 3, minTemp = -1.0, maxTemp = 1.0, maxPop = 23),
        DayOutlook("2026-12-01", code = 2, minTemp = -2.0, maxTemp = 2.0, maxPop = 3),
        DayOutlook("2026-12-02", code = 3, minTemp = -3.0, maxTemp = 4.0, maxPop = 150),
        DayOutlook("2026-12-03", code = 3, minTemp = -9.0, maxTemp = 9.0),
    )

    @Test
    fun `the list starts today and shows six days`() {
        val rows = WeatherOutlook.dayRows(days, LocalDate.parse("2026-11-27"))
        assertEquals(6, rows.size)
        assertEquals(LocalDate.parse("2026-11-27"), rows.first().date)
        assertEquals(LocalDate.parse("2026-12-02"), rows.last().date)
        assertTrue(rows.first().isToday)
        assertEquals(1, rows.count { it.isToday })
        assertEquals(100, rows.last().maxPop)
    }

    @Test
    fun `all bars share the scale of the shown days`() {
        // Shown: lows down to -4°, highs up to 4°. The day after the list (-9° to 9°) does not stretch it.
        val rows = WeatherOutlook.dayRows(days, LocalDate.parse("2026-11-27"))
        val coldest = rows.first { it.minTemp == -4.0 }
        val warmest = rows.first { it.maxTemp == 4.0 }
        assertEquals(0f, coldest.barStart, 1e-6f)
        assertEquals(0.5f, coldest.barEnd, 1e-6f)
        assertEquals(1f, warmest.barEnd, 1e-6f)
        rows.forEach { assertTrue("$it", it.barStart in 0f..1f && it.barEnd in it.barStart..1f) }
    }

    @Test
    fun `odd day entries do not break the list`() {
        val odd = listOf(
            DayOutlook("tomorrow", code = 0, minTemp = 0.0, maxTemp = 1.0),
            DayOutlook("2026-11-28", code = 0, minTemp = 6.0, maxTemp = 2.0),
            DayOutlook("2026-11-27", code = 0, minTemp = 3.0, maxTemp = 3.0),
            DayOutlook("2026-11-27", code = 99, minTemp = 0.0, maxTemp = 9.0),
        )
        val rows = WeatherOutlook.dayRows(odd, LocalDate.parse("2026-11-27"))
        assertEquals(2, rows.size)
        // A swapped range is put right; the second entry for the same day is dropped.
        assertEquals(2.0, rows[1].minTemp, 0.0)
        assertEquals(6.0, rows[1].maxTemp, 0.0)
        assertEquals(0, rows[0].code)
        assertTrue(WeatherOutlook.dayRows(emptyList(), LocalDate.parse("2026-11-27")).isEmpty())
    }

    // --- snapshot ------------------------------------------------------------------------------

    private val base = WeatherFixtures.foggyAutumn

    @Test
    fun `today's range comes from the day list, else from today's window`() {
        val today = LocalDate.parse("2026-10-06")
        val listed = base.copy(home = base.home.copy(days = listOf(DayOutlook("2026-10-06", 45, minTemp = 6.0, maxTemp = 18.0))))
        assertEquals(6.0 to 18.0, WeatherOutlook.todayRange(listed, today))
        assertEquals(13.0 to 21.0, WeatherOutlook.todayRange(base, today))
        assertNull(WeatherOutlook.todayRange(base.copy(day = base.day.copy(isTomorrow = true)), today))
        assertNull(WeatherOutlook.todayRange(base, today.plusDays(1)))
    }

    @Test
    fun `an old snapshot shows the day window, a new one home and the day place`() {
        // Stored before the hours from now on existed.
        val old = WeatherOutlook.places(base)
        assertEquals(listOf(Place.LEIPZIG), old.map { it.place })
        assertEquals(base.day.hours, old.single().hourly)

        val fresh = base.copy(home = base.home.copy(hourly = hourly), day = base.day.copy(hourly = hourly.take(5)))
        assertEquals(listOf(Place.BAD_DUEBEN, Place.LEIPZIG), WeatherOutlook.places(fresh).map { it.place })

        val onePlace = fresh.copy(day = fresh.day.copy(place = Place.BAD_DUEBEN))
        assertEquals(listOf(Place.BAD_DUEBEN), WeatherOutlook.places(onePlace).map { it.place })
    }
}
