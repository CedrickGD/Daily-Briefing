package com.cedrickgd.morgenbriefing.ui.components

import com.cedrickgd.morgenbriefing.domain.Condition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

/** The numbers behind the weather card's graphics: colour scale, UV, sun, felt, drag lock, columns. */
class WeatherGaugesTest {

    private fun channels(argb: Int) = listOf((argb shr 16) and 0xFF, (argb shr 8) and 0xFF, argb and 0xFF)

    @Test
    fun `a stop's own temperature gets exactly its colour, beyond the ends the end colour`() {
        for (stop in WeatherGauges.TEMP_STOPS) {
            assertEquals(stop.dark.toInt(), WeatherGauges.tempArgb(stop.celsius, dark = true))
            assertEquals(stop.light.toInt(), WeatherGauges.tempArgb(stop.celsius, dark = false))
        }
        val first = WeatherGauges.TEMP_STOPS.first()
        val last = WeatherGauges.TEMP_STOPS.last()
        assertEquals(first.dark.toInt(), WeatherGauges.tempArgb(-40.0, dark = true))
        assertEquals(last.light.toInt(), WeatherGauges.tempArgb(48.0, dark = false))
        assertEquals(first.light.toInt(), WeatherGauges.tempArgb(Double.NaN, dark = false))
    }

    @Test
    fun `cold is blue and warm is not`() {
        val (r1, _, b1) = channels(WeatherGauges.tempArgb(-8.0, dark = true))
        val (r2, _, b2) = channels(WeatherGauges.tempArgb(24.0, dark = true))
        assertTrue("cold leans blue", b1 > r1)
        assertTrue("warm leans red", r2 > b2)
    }

    @Test
    fun `between two stops the colour blends, halfway is halfway`() {
        val a = WeatherGauges.TEMP_STOPS[2]
        val b = WeatherGauges.TEMP_STOPS[3]
        val mid = WeatherGauges.tempArgb((a.celsius + b.celsius) / 2, dark = false)
        val expected = WeatherGauges.lerpArgb(a.light.toInt(), b.light.toInt(), 0.5f)
        assertEquals(expected, mid)
        // Fully opaque, always.
        assertEquals(0xFF, (mid ushr 24) and 0xFF)
    }

    /** Relative luminance (WCAG) of an ARGB colour. */
    private fun luminance(argb: Int): Double = channels(argb).map { c ->
        val s = c / 255.0
        if (s <= 0.03928) s / 12.92 else Math.pow((s + 0.055) / 1.055, 2.4)
    }.let { (r, g, b) -> 0.2126 * r + 0.7152 * g + 0.0722 * b }

    private fun contrast(a: Int, b: Int): Double {
        val (hi, lo) = listOf(luminance(a), luminance(b)).sortedDescending()
        return (hi + 0.05) / (lo + 0.05)
    }

    @Test
    fun `every bar colour stands out from its glass by at least 3 to 1`() {
        // The pale glass of the light theme and the night glass of the dark theme, at their brightest/darkest.
        val paleGlass = 0xFFF4F3F8.toInt()
        val nightGlass = 0xFF363A4A.toInt()
        for (t in -20..35) {
            val light = WeatherGauges.tempArgb(t.toDouble(), dark = false)
            val dark = WeatherGauges.tempArgb(t.toDouble(), dark = true)
            assertTrue("light $t°: ${contrast(light, paleGlass)}", contrast(light, paleGlass) >= 3.0)
            assertTrue("dark $t°: ${contrast(dark, nightGlass)}", contrast(dark, nightGlass) >= 3.0)
        }
    }

    @Test
    fun `UV bands follow the WHO and the scale ends at 11`() {
        assertEquals(listOf(0, 0, 0, 1, 1, 1, 2, 2, 3, 3, 3, 4, 4), (0..12).map { WeatherGauges.uvBand(it.toDouble()) })
        assertEquals(0, WeatherGauges.uvBand(2.4))
        assertEquals(1, WeatherGauges.uvBand(2.6))
        assertEquals(1f, WeatherGauges.uvFraction(14.0), 0f)
        assertEquals(0f, WeatherGauges.uvFraction(-1.0), 0f)
        assertEquals(0.5f, WeatherGauges.uvFraction(5.5), 1e-6f)
    }

    @Test
    fun `the sun's progress runs from rise to set and is null at night`() {
        val rise = LocalTime.of(7, 0)
        val set = LocalTime.of(17, 0)
        assertEquals(0f, WeatherGauges.sunProgress(rise, rise, set)!!, 0f)
        assertEquals(0.5f, WeatherGauges.sunProgress(LocalTime.NOON, rise, set)!!, 0f)
        assertEquals(1f, WeatherGauges.sunProgress(set, rise, set)!!, 0f)
        assertNull(WeatherGauges.sunProgress(LocalTime.of(6, 59), rise, set))
        assertNull(WeatherGauges.sunProgress(LocalTime.of(20, 0), rise, set))
        assertNull(WeatherGauges.sunProgress(LocalTime.NOON, set, rise))
        assertNull(WeatherGauges.sunProgress(null, rise, set))
    }

    @Test
    fun `felt and measured sit symmetric around the middle and never at the ends`() {
        assertEquals(-5, WeatherGauges.feelsDelta(-2.0, -7.2))
        assertEquals(0, WeatherGauges.feelsDelta(10.0, 10.4))
        val (same, sameFelt) = WeatherGauges.feelsMarks(4.0, 4.0)
        assertEquals(0.5f, same, 0f)
        assertEquals(0.5f, sameFelt, 0f)
        val (m, f) = WeatherGauges.feelsMarks(-2.0, -7.0)
        assertTrue("colder lies left", f < m)
        assertEquals(1f, m + f, 1e-6f)
        val (wideM, wideF) = WeatherGauges.feelsMarks(0.0, -30.0)
        assertTrue(wideF >= 0.1f - 1e-6f && wideM <= 0.9f + 1e-6f)
    }

    @Test
    fun `a drag locks to the way it first moves past the slop`() {
        assertNull(WeatherGauges.dragLock(3f, 2f, slop = 8f))
        assertEquals(DragAxis.HORIZONTAL, WeatherGauges.dragLock(-12f, 4f, slop = 8f))
        assertEquals(DragAxis.VERTICAL, WeatherGauges.dragLock(5f, 14f, slop = 8f))
        // A diagonal that is just more sideways stays with the strip.
        assertEquals(DragAxis.HORIZONTAL, WeatherGauges.dragLock(10f, -9f, slop = 8f))
    }

    @Test
    fun `strip columns leave half a column at the edge and never shrink below the minimum`() {
        val width = WeatherGauges.stripColumnWidth(359f, 52f)
        assertTrue(width >= 52f)
        val visible = 359f / width
        assertEquals(0.5f, visible - visible.toInt(), 1e-3f)
        assertEquals(80f, WeatherGauges.stripColumnWidth(60f, 80f), 0f)
        assertEquals(52f, WeatherGauges.stripColumnWidth(0f, 52f), 0f)
    }

    @Test
    fun `every condition has a symbol, with a moon instead of a sun at night`() {
        for (condition in Condition.entries) {
            val day = SymbolParts.of(condition, isDay = true)
            val night = SymbolParts.of(condition, isDay = false)
            assertTrue("$condition", day.sun != SymbolParts.Sky.NONE || day.cloud != SymbolParts.CloudKind.NONE)
            assertTrue("$condition", night.sun != SymbolParts.Sky.SUN && night.sun != SymbolParts.Sky.SMALL_SUN)
        }
        assertEquals(SymbolParts.Fall.BOLT, SymbolParts.of(Condition.THUNDER, true).fall)
        assertEquals(SymbolParts.Fall.SNOW, SymbolParts.of(Condition.SNOW, false).fall)
    }
}
