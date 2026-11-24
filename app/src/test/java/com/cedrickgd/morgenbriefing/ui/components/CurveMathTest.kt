package com.cedrickgd.morgenbriefing.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min

class CurveMathTest {

    private val xs = floatArrayOf(0f, 40f, 80f, 120f, 160f, 200f, 240f)

    @Test
    fun curvePassesThroughEveryPoint() {
        val ys = floatArrayOf(120f, 100f, 60f, 55f, 70f, 70f, 90f)
        val m = CurveMath.monotoneTangents(xs, ys)
        for (i in xs.indices) {
            assertEquals(ys[i], CurveMath.valueAt(xs[i], xs, ys, m), 1e-3f)
        }
    }

    @Test
    fun curveNeverOvershootsBetweenPoints() {
        val ys = floatArrayOf(120f, 118f, 40f, 39f, 110f, 110f, 20f)
        val m = CurveMath.monotoneTangents(xs, ys)
        for (i in 0 until xs.size - 1) {
            val lo = min(ys[i], ys[i + 1])
            val hi = max(ys[i], ys[i + 1])
            var x = xs[i]
            while (x <= xs[i + 1]) {
                val y = CurveMath.valueAt(x, xs, ys, m)
                assertTrue("overshoot at x=$x: $y not in [$lo, $hi]", y >= lo - 1e-3f && y <= hi + 1e-3f)
                x += 1f
            }
        }
    }

    @Test
    fun flatStretchStaysFlat() {
        val ys = floatArrayOf(80f, 80f, 80f, 50f, 50f, 50f, 50f)
        val m = CurveMath.monotoneTangents(xs, ys)
        assertEquals(0f, m[0], 0f)
        assertEquals(0f, m[1], 0f)
        for (x in 0..80) assertEquals(80f, CurveMath.valueAt(x.toFloat(), xs, ys, m), 1e-3f)
        for (x in 120..240) assertEquals(50f, CurveMath.valueAt(x.toFloat(), xs, ys, m), 1e-3f)
    }

    @Test
    fun valueAtClampsOutsideTheRange() {
        val ys = floatArrayOf(10f, 20f, 30f, 40f, 50f, 60f, 70f)
        val m = CurveMath.monotoneTangents(xs, ys)
        assertEquals(10f, CurveMath.valueAt(-50f, xs, ys, m), 0f)
        assertEquals(70f, CurveMath.valueAt(500f, xs, ys, m), 0f)
    }

    @Test
    fun handlesTwoPointsAndSinglePoint() {
        val two = CurveMath.monotoneTangents(floatArrayOf(0f, 10f), floatArrayOf(0f, 5f))
        assertEquals(0.5f, two[0], 1e-6f)
        assertEquals(0.5f, two[1], 1e-6f)
        assertEquals(0f, CurveMath.monotoneTangents(floatArrayOf(3f), floatArrayOf(7f))[0], 0f)
    }

    @Test
    fun `hours spread across the chart, the outer ones on the insets`() {
        // A 360 dp card with the chart's 6 dp inset: 10 to 18 Uhr on nine points, 43.5 dp apart.
        val xs = CurveMath.pointXs(9, width = 360f, inset = 6f)
        assertEquals(6f, xs.first(), 1e-3f)
        assertEquals(354f, xs.last(), 1e-3f)
        assertEquals(43.5f, xs[1] - xs[0], 1e-3f)
        assertEquals(1, CurveMath.pointXs(1, 360f, 6f).size)
        assertEquals(0, CurveMath.pointXs(0, 360f, 6f).size)
    }

    @Test
    fun `labels stay inside the chart`() {
        // In the middle: centred on its hour.
        assertEquals(170f, CurveMath.labelLeft(center = 180f, labelWidth = 20f, width = 360f, margin = 2f), 0f)
        // The first hour sits 6 dp from the edge: its label is pushed in, never past the margin.
        assertEquals(2f, CurveMath.labelLeft(center = 6f, labelWidth = 24f, width = 360f, margin = 2f), 0f)
        // The last hour likewise, on the right.
        assertEquals(334f, CurveMath.labelLeft(center = 354f, labelWidth = 24f, width = 360f, margin = 2f), 0f)
        // A label wider than the chart starts at the margin.
        assertEquals(2f, CurveMath.labelLeft(center = 20f, labelWidth = 400f, width = 360f, margin = 2f), 0f)
    }

    @Test
    fun `a touch means the nearest hour`() {
        // Nine hours on the text edge of a 320 dp chart: 40 dp apart.
        assertEquals(0, CurveMath.indexAt(0f, 9, width = 320f, inset = 0f))
        assertEquals(0, CurveMath.indexAt(19.9f, 9, 320f, 0f))
        assertEquals(1, CurveMath.indexAt(20.1f, 9, 320f, 0f))
        assertEquals(4, CurveMath.indexAt(165f, 9, 320f, 0f))
        assertEquals(8, CurveMath.indexAt(320f, 9, 320f, 0f))
        // With an inset the hours start on it.
        assertEquals(1, CurveMath.indexAt(50f, 9, width = 360f, inset = 6f))
    }

    @Test
    fun `a drag past the chart stays on the first and the last hour`() {
        assertEquals(0, CurveMath.indexAt(-80f, 9, 320f, 0f))
        assertEquals(8, CurveMath.indexAt(900f, 9, 320f, 0f))
        assertEquals(0, CurveMath.indexAt(100f, 1, 320f, 0f))
        assertEquals(0, CurveMath.indexAt(100f, 0, 320f, 0f))
        assertEquals(0, CurveMath.indexAt(100f, 9, width = 0f, inset = 0f))
    }

    @Test
    fun `every hour snaps to itself`() {
        val xs = CurveMath.pointXs(9, 284f, 0f)
        for (i in xs.indices) assertEquals(i, CurveMath.indexAt(xs[i], 9, 284f, 0f))
    }

    @Test
    fun `the axis names fewer hours when they stand close`() {
        // 10 to 18 Uhr, 40 dp apart, labels need 30 dp: every hour.
        assertEquals(1, CurveMath.labelStride(9, step = 40f, minGap = 30f))
        // 31 dp apart at a large font (labels need 36 dp): every second, and 18 Uhr is on it.
        assertEquals(2, CurveMath.labelStride(9, step = 31f, minGap = 36f))
        // Every third hour would do; every fourth also reaches the last hour.
        assertEquals(4, CurveMath.labelStride(9, step = 14f, minGap = 40f))
        // Eight hours (seven steps): no stride lands on the last one, so the tightest that fits.
        assertEquals(2, CurveMath.labelStride(8, step = 20f, minGap = 30f))
        // Ten hours: every third reaches the last.
        assertEquals(3, CurveMath.labelStride(10, step = 20f, minGap = 30f))
        assertEquals(listOf(0, 2, 4, 6, 8), CurveMath.labelIndices(9, 2))
        assertEquals(listOf(0, 3, 6, 9), CurveMath.labelIndices(10, 3))
        assertEquals(listOf(0, 1), CurveMath.labelIndices(2, 0))
        assertEquals(emptyList<Int>(), CurveMath.labelIndices(0, 2))
    }

    @Test
    fun `the stride never leaves the window`() {
        assertEquals(1, CurveMath.labelStride(2, step = 5f, minGap = 400f))
        assertEquals(8, CurveMath.labelStride(9, step = 5f, minGap = 400f))
        assertEquals(1, CurveMath.labelStride(9, step = 0f, minGap = 30f))
    }

    @Test
    fun `one emoji per stretch of the same weather`() {
        val runs = CurveMath.runs(listOf("fog", "fog", "sun", "sun", "sun", "cloud", "sun"))
        assertEquals(listOf(0..1, 2..4, 5..5, 6..6), runs)
        assertEquals(listOf(0..3), CurveMath.runs(listOf("sun", "sun", "sun", "sun")))
        assertEquals(emptyList<IntRange>(), CurveMath.runs(emptyList()))
    }

    @Test
    fun `emojis too close to the one before are left out`() {
        val centers = floatArrayOf(20f, 30f, 90f, 100f, 180f)
        assertEquals(listOf(0, 2, 4), CurveMath.thinned(centers, minGap = 30f))
        assertEquals(listOf(0, 1, 2, 3, 4), CurveMath.thinned(centers, minGap = 5f))
        assertEquals(listOf(0), CurveMath.thinned(centers, minGap = 500f))
    }

    @Test
    fun `the curve marks its warmest and its coldest hour`() {
        assertEquals(4 to 0, CurveMath.extremes(listOf(13.0, 15.5, 19.0, 21.0, 21.4, 21.0, 20.0)))
        // Ties: the first of each.
        assertEquals(1 to 0, CurveMath.extremes(listOf(2.0, 5.0, 5.0, 2.0)))
        // A flat day gets one marker.
        assertEquals(0 to null, CurveMath.extremes(listOf(4.0, 4.0, 4.0)))
        assertEquals(0 to null, CurveMath.extremes(emptyList()))
    }

    @Test
    fun `the chart's bands follow each other without overlap`() {
        // 1 px per dp, default text sizes: emoji 19, marker labels 18, axis 22.
        val b = CurveMath.chartBands(emojiHeight = 19f, labelHeight = 18f, axisHeight = 22f, dp = 1f)
        assertEquals(22f, b.emojiRow, 0f)
        // The warmest hour's label fits between the emoji row and its marker.
        assertEquals(b.emojiRow + 2f + 18f + 4f + 4f, b.curveTop, 0f)
        assertEquals(56f, b.curveBottom - b.curveTop, 0f)
        // The coldest hour's label fits between its marker and the rain bars.
        assertTrue(b.barTop - b.curveBottom >= 4f + 4f + 18f)
        assertEquals(12f, b.plotBottom - b.barTop, 0f)
        assertEquals(22f, b.height - b.axisTop, 0f)
        assertEquals(174f, b.height, 0f)
    }

    @Test
    fun `larger text makes the chart taller, never tighter`() {
        val normal = CurveMath.chartBands(emojiHeight = 19f, labelHeight = 18f, axisHeight = 22f, dp = 1f)
        val large = CurveMath.chartBands(emojiHeight = 25f, labelHeight = 24f, axisHeight = 28f, dp = 1f)
        assertEquals(27f, large.emojiRow, 0f)
        assertEquals(normal.curveBottom - normal.curveTop, large.curveBottom - large.curveTop, 0f)
        assertTrue(large.curveTop - large.emojiRow >= 24f)
        assertTrue(large.barTop - large.curveBottom >= 24f)
        assertTrue(large.height > normal.height)
        // Twice the density, twice the size.
        val dense = CurveMath.chartBands(emojiHeight = 38f, labelHeight = 36f, axisHeight = 44f, dp = 2f)
        assertEquals(normal.height * 2f, dense.height, 0f)
    }
}
