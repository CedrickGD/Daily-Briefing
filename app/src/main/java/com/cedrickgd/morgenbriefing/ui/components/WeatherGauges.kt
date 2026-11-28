package com.cedrickgd.morgenbriefing.ui.components

import java.time.Duration
import java.time.LocalTime
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The small graphics of the weather card, as numbers: where a temperature sits on the colour
 * scale, how far the sun has come, where a UV index or a felt temperature lands on its scale.
 * Pure, so the drawing code only paints what these functions decide.
 */
internal object WeatherGauges {

    /** One stop of the temperature colours: from this temperature on, this colour (ARGB). */
    data class TempStop(val celsius: Double, val dark: Long, val light: Long)

    /**
     * Cold to warm: blue, teal, amber, orange, red. The dark variants are bright enough for the
     * night glass, the light ones dark enough (at least 3:1) for the pale glass.
     */
    val TEMP_STOPS = listOf(
        TempStop(-20.0, 0xFF9AB8FF, 0xFF3A64C8),
        TempStop(-5.0, 0xFF8CC8FF, 0xFF2C78C8),
        TempStop(5.0, 0xFF7FD6D0, 0xFF1A7F7D),
        TempStop(15.0, 0xFFFFD36A, 0xFFA87400),
        TempStop(25.0, 0xFFFFA05C, 0xFFC0591A),
        TempStop(35.0, 0xFFFF6F61, 0xFFB8352C),
    )

    /** The colour of [celsius] on the temperature scale, as ARGB; beyond the ends the end colour. */
    fun tempArgb(celsius: Double, dark: Boolean): Int {
        val stops = TEMP_STOPS
        val pick: (TempStop) -> Long = { if (dark) it.dark else it.light }
        if (celsius.isNaN() || celsius <= stops.first().celsius) return pick(stops.first()).toInt()
        if (celsius >= stops.last().celsius) return pick(stops.last()).toInt()
        val upper = stops.indexOfFirst { it.celsius >= celsius }
        val a = stops[upper - 1]
        val b = stops[upper]
        val t = ((celsius - a.celsius) / (b.celsius - a.celsius)).toFloat()
        return lerpArgb(pick(a).toInt(), pick(b).toInt(), t)
    }

    /** Channel-wise blend of two ARGB colours. */
    fun lerpArgb(from: Int, to: Int, t: Float): Int {
        val f = t.coerceIn(0f, 1f)
        fun ch(shift: Int): Int {
            val a = (from shr shift) and 0xFF
            val b = (to shr shift) and 0xFF
            return ((a + (b - a) * f).roundToInt() and 0xFF) shl shift
        }
        return ch(24) or ch(16) or ch(8) or ch(0)
    }

    /** Where [value] lies between [low] and [high], 0–1 (0.5 when the scale has no width). */
    fun fraction(value: Double, low: Double, high: Double): Float {
        if (high - low < 1e-9) return 0.5f
        return ((value - low) / (high - low)).coerceIn(0.0, 1.0).toFloat()
    }

    /** The UV scale ends at 11 ("11+"): an index of 12 sits at its end too. */
    const val UV_TOP = 11.0

    /** WHO bands of the UV index: 0 low (0–2), 1 moderate (3–5), 2 high (6–7), 3 very high (8–10), 4 extreme (11+). */
    fun uvBand(uv: Double): Int {
        val rounded = uv.roundToInt()
        return when {
            rounded <= 2 -> 0
            rounded <= 5 -> 1
            rounded <= 7 -> 2
            rounded <= 10 -> 3
            else -> 4
        }
    }

    /** Where the index sits on the 0–11+ scale, 0–1. */
    fun uvFraction(uv: Double): Float = fraction(uv, 0.0, UV_TOP)

    /** Where the bands of [uvBand] begin on the 0–11 scale (the band runs to the next start). */
    val UV_BAND_STARTS = listOf(0.0, 2.5, 5.5, 7.5, 10.5)

    /**
     * How far the sun has come between [sunrise] and [sunset] at [now], 0–1; null while it is
     * below the horizon or when a time is missing.
     */
    fun sunProgress(now: LocalTime?, sunrise: LocalTime?, sunset: LocalTime?): Float? {
        if (now == null || sunrise == null || sunset == null || !sunset.isAfter(sunrise)) return null
        if (now.isBefore(sunrise) || now.isAfter(sunset)) return null
        val day = Duration.between(sunrise, sunset).seconds.toDouble()
        return (Duration.between(sunrise, now).seconds / day).toFloat().coerceIn(0f, 1f)
    }

    /** Felt minus measured, rounded to whole degrees (negative: it feels colder). */
    fun feelsDelta(measured: Double, felt: Double): Int = (felt - measured).roundToInt()

    /**
     * Where the measured and the felt temperature sit on a short scale around both, 0–1: the two
     * points lie symmetric around the middle, a few degrees apart stay close, a big gap spreads
     * them toward the ends (never past 0.1 / 0.9).
     */
    fun feelsMarks(measured: Double, felt: Double): Pair<Float, Float> {
        val diff = felt - measured
        val half = max(abs(diff), 6.0)
        val spread = (diff / half * 0.4).toFloat()
        return (0.5f - spread / 2f) to (0.5f + spread / 2f)
    }

    /** Wind and gusts share one scale up to storm force (Beaufort 10). */
    const val WIND_TOP_KMH = 90.0

    fun windFraction(kmh: Double): Float = fraction(kmh, 0.0, WIND_TOP_KMH)

    /** The visibility bar ends at 10 km: anything beyond is "clear". */
    const val VISIBILITY_TOP_M = 10_000.0

    /**
     * Which way the first touch movement goes: null while it is shorter than [slop], else
     * horizontal when it moves more sideways than up or down.
     */
    fun dragLock(dx: Float, dy: Float, slop: Float): DragAxis? = when {
        abs(dx) <= slop && abs(dy) <= slop -> null
        abs(dx) > abs(dy) -> DragAxis.HORIZONTAL
        else -> DragAxis.VERTICAL
    }

    /**
     * Column width for the hourly strip: as many columns of at least [minColumn] as fit in [width],
     * then widened so the last visible one is cut in half, which shows there is more to slide.
     * Never narrower than [minColumn].
     */
    fun stripColumnWidth(width: Float, minColumn: Float): Float {
        if (width <= 0f || minColumn <= 0f) return minColumn
        val count = (width / minColumn + 0.5f).toInt()
        if (count < 2) return max(minColumn, width)
        return max(minColumn, width / (count - 0.5f))
    }
}

internal enum class DragAxis { HORIZONTAL, VERTICAL }
