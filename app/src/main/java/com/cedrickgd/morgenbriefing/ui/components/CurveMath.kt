package com.cedrickgd.morgenbriefing.ui.components

import androidx.compose.ui.graphics.Path
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Monotone cubic interpolation (Fritsch–Carlson). Unlike a plain Catmull-Rom/Bezier smoothing,
 * the curve never overshoots the data: between two equal temperatures it stays flat, and a
 * peak in the data is a peak in the line — important for an honest temperature chart.
 */
internal object CurveMath {

    /** Tangent (dy/dx) at every point; [xs] must be strictly increasing. */
    fun monotoneTangents(xs: FloatArray, ys: FloatArray): FloatArray {
        require(xs.size == ys.size) { "xs and ys differ in size" }
        val n = xs.size
        val m = FloatArray(n)
        if (n < 2) return m

        val secants = FloatArray(n - 1) { i -> (ys[i + 1] - ys[i]) / (xs[i + 1] - xs[i]) }
        m[0] = secants[0]
        m[n - 1] = secants[n - 2]
        for (i in 1 until n - 1) {
            val a = secants[i - 1]
            val b = secants[i]
            m[i] = if (a * b <= 0f) 0f else (a + b) / 2f
        }
        for (i in 0 until n - 1) {
            val d = secants[i]
            if (d == 0f) {
                m[i] = 0f
                m[i + 1] = 0f
                continue
            }
            val alpha = m[i] / d
            val beta = m[i + 1] / d
            val s = alpha * alpha + beta * beta
            if (s > 9f) {
                val tau = 3f / sqrt(s)
                m[i] = tau * alpha * d
                m[i + 1] = tau * beta * d
            }
        }
        return m
    }

    /**
     * Cubic Bezier path through all points. Control points sit at ⅓ of each segment's width, so
     * x grows linearly along every segment and [valueAt] gives the exact y of the drawn line.
     */
    fun smoothPath(xs: FloatArray, ys: FloatArray, tangents: FloatArray, path: Path = Path()): Path {
        if (xs.isEmpty()) return path
        path.moveTo(xs[0], ys[0])
        for (i in 0 until xs.size - 1) {
            val h = xs[i + 1] - xs[i]
            path.cubicTo(
                xs[i] + h / 3f, ys[i] + tangents[i] * h / 3f,
                xs[i + 1] - h / 3f, ys[i + 1] - tangents[i + 1] * h / 3f,
                xs[i + 1], ys[i + 1],
            )
        }
        return path
    }

    /** y of the smooth curve at [x] (cubic Hermite form of [smoothPath]); clamps outside. */
    fun valueAt(x: Float, xs: FloatArray, ys: FloatArray, tangents: FloatArray): Float {
        if (xs.isEmpty()) return 0f
        if (x <= xs.first()) return ys.first()
        if (x >= xs.last()) return ys.last()
        var i = 0
        while (i < xs.size - 2 && x > xs[i + 1]) i++
        val h = xs[i + 1] - xs[i]
        val t = (x - xs[i]) / h
        val t2 = t * t
        val t3 = t2 * t
        val h00 = 2 * t3 - 3 * t2 + 1
        val h10 = t3 - 2 * t2 + t
        val h01 = -2 * t3 + 3 * t2
        val h11 = t3 - t2
        return h00 * ys[i] + h10 * h * tangents[i] + h01 * ys[i + 1] + h11 * h * tangents[i + 1]
    }

    /**
     * x of [n] evenly spaced points across [width], [inset] in from both edges (the first and the
     * last hour sit on the insets). A single point sits on the left inset.
     */
    fun pointXs(n: Int, width: Float, inset: Float): FloatArray {
        if (n <= 0) return FloatArray(0)
        val step = if (n > 1) (width - 2 * inset) / (n - 1) else 0f
        return FloatArray(n) { inset + it * step }
    }

    /**
     * The left edge of a label [labelWidth] wide, centred on [center] where it fits, else kept
     * [margin] inside the chart's [width]: the labels of the first and the last hour never leave the card.
     */
    fun labelLeft(center: Float, labelWidth: Float, width: Float, margin: Float): Float {
        val max = width - margin - labelWidth
        if (max <= margin) return margin
        return (center - labelWidth / 2f).coerceIn(margin, max)
    }

    /**
     * The hour a touch at [x] means: the nearest of [n] points laid out by [pointXs]. Touches left
     * of the first and right of the last hour stay on them, so a drag never loses the scrubber.
     */
    fun indexAt(x: Float, n: Int, width: Float, inset: Float): Int {
        if (n <= 1) return 0
        val step = (width - 2 * inset) / (n - 1)
        if (step <= 0f) return 0
        return ((x - inset) / step).roundToInt().coerceIn(0, n - 1)
    }

    /**
     * The distance in hours between two labels on the axis, so that they are at least [minGap]
     * apart ([step] between neighbouring hours). A stride one hour coarser wins where it also
     * lands on the last hour: the axis then names both ends of the window.
     */
    fun labelStride(n: Int, step: Float, minGap: Float): Int {
        val last = n - 1
        if (last <= 1 || step <= 0f) return 1
        val needed = ceil(minGap / step).toInt().coerceIn(1, last)
        return (needed..minOf(needed + 1, last)).firstOrNull { last % it == 0 } ?: needed
    }

    /** The labelled hours of an axis of [n] hours: the first and every [stride]-th after it. */
    fun labelIndices(n: Int, stride: Int): List<Int> =
        if (n <= 0) emptyList() else (0 until n step max(stride, 1)).toList()

    /** Stretches of equal neighbours in [keys] (hours with the same condition) as index ranges. */
    fun runs(keys: List<String>): List<IntRange> {
        val out = mutableListOf<IntRange>()
        var start = 0
        for (i in 1..keys.size) {
            if (i == keys.size || keys[i] != keys[start]) {
                if (i > start) out += start until i
                start = i
            }
        }
        return out
    }

    /**
     * Which of the labels centred on [centers] (ascending) are drawn so that two neighbours keep
     * [minGap] between their centres: the first stays, each later one only with enough room.
     */
    fun thinned(centers: FloatArray, minGap: Float): List<Int> {
        val kept = mutableListOf<Int>()
        for (i in centers.indices) {
            if (kept.isEmpty() || centers[i] - centers[kept.last()] >= minGap) kept += i
        }
        return kept
    }

    /**
     * The hours that get a marker on the curve: the first highest value and the first lowest one.
     * The low is null on a flat day (one marker says it all).
     */
    fun extremes(values: List<Double>): Pair<Int, Int?> {
        if (values.isEmpty()) return 0 to null
        val high = values.indices.maxByOrNull { values[it] } ?: 0
        val low = values.indices.minByOrNull { values[it] } ?: 0
        return high to low.takeIf { values[it] < values[high] }
    }

    /**
     * Vertical layout of the day chart in px, top to bottom: the condition row, the label of the
     * warmest hour, the curve, the label of the coldest hour, the rain bars and the hour axis with
     * the scrubber's thumb. Every band grows with its text ([labelHeight], [emojiHeight],
     * [axisHeight] are measured), so large fonts never push one label into another. [dp] is the
     * px of one dp.
     */
    fun chartBands(emojiHeight: Float, labelHeight: Float, axisHeight: Float, dp: Float): ChartBands {
        val emojiRow = max(22 * dp, emojiHeight + 2 * dp)
        val curveTop = emojiRow + 2 * dp + labelHeight + MARKER_GAP_DP * dp + MARKER_RADIUS_DP * dp
        val curveBottom = curveTop + CURVE_DP * dp
        val barTop = curveBottom + MARKER_RADIUS_DP * dp + MARKER_GAP_DP * dp + labelHeight + 2 * dp
        val plotBottom = barTop + BAR_MAX_DP * dp
        val axisTop = plotBottom + 6 * dp
        return ChartBands(emojiRow, curveTop, curveBottom, barTop, plotBottom, axisTop, axisTop + axisHeight)
    }

    /** Radius of the markers on the curve, and how far their labels stand off, in dp. */
    const val MARKER_RADIUS_DP = 4f
    const val MARKER_GAP_DP = 4f

    /** Height of the curve's band and of a rain bar at 100 %, in dp. */
    const val CURVE_DP = 56f
    const val BAR_MAX_DP = 12f
}

/** See [CurveMath.chartBands]; all values are px from the chart's top. */
internal data class ChartBands(
    val emojiRow: Float,
    val curveTop: Float,
    val curveBottom: Float,
    val barTop: Float,
    val plotBottom: Float,
    val axisTop: Float,
    val height: Float,
)
