package com.cedrickgd.morgenbriefing.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CurveMathTest {

    private val xs = floatArrayOf(0f, 40f, 80f, 120f, 160f, 200f, 240f)

    @Test
    fun `a peak in the data is a peak in the line`() {
        val ys = floatArrayOf(120f, 100f, 60f, 55f, 70f, 70f, 90f)
        val m = CurveMath.monotoneTangents(xs, ys)
        // 55 is the lowest point: the line is level there, so it never dips below it.
        assertEquals(0f, m[3], 0f)
    }

    @Test
    fun `the line never overshoots between two points`() {
        val ys = floatArrayOf(120f, 118f, 40f, 39f, 110f, 110f, 20f)
        val m = CurveMath.monotoneTangents(xs, ys)
        for (i in 0 until xs.size - 1) {
            val secant = (ys[i + 1] - ys[i]) / (xs[i + 1] - xs[i])
            if (secant == 0f) continue
            val alpha = m[i] / secant
            val beta = m[i + 1] / secant
            // Fritsch-Carlson: both tangents point the segment's way and stay inside the circle of radius 3.
            assertTrue("segment $i: $alpha, $beta", alpha >= 0f && beta >= 0f)
            assertTrue("segment $i: $alpha, $beta", alpha * alpha + beta * beta <= 9f + 1e-3f)
        }
    }

    @Test
    fun `a flat stretch stays flat`() {
        val ys = floatArrayOf(80f, 80f, 80f, 50f, 50f, 50f, 50f)
        val m = CurveMath.monotoneTangents(xs, ys)
        for (i in listOf(0, 1, 2, 3, 4, 5, 6)) assertEquals("tangent $i", 0f, m[i], 0f)
    }

    @Test
    fun `two points and a single point`() {
        val two = CurveMath.monotoneTangents(floatArrayOf(0f, 10f), floatArrayOf(0f, 5f))
        assertEquals(0.5f, two[0], 1e-6f)
        assertEquals(0.5f, two[1], 1e-6f)
        assertEquals(0f, CurveMath.monotoneTangents(floatArrayOf(3f), floatArrayOf(7f))[0], 0f)
    }
}
