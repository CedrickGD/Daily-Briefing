package com.cedrickgd.morgenbriefing.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import com.cedrickgd.morgenbriefing.domain.Condition
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The inks of the weather symbols. Each part keeps its own colour (sun amber, cloud neutral, rain
 * blue, snow pale, bolt yellow) and has a dark and a light variant: on the pale glass the cloud
 * gets a darker fill and an outline, so it never fades into the card.
 */
@Immutable
internal data class SymbolInk(
    val sun: Color,
    val sunRay: Color,
    val moon: Color,
    val cloud: Color,
    val cloudBack: Color,
    val cloudWet: Color,
    val cloudEdge: Color?,
    val rain: Color,
    val snow: Color,
    val snowEdge: Color?,
    val bolt: Color,
    val boltEdge: Color?,
    val fog: Color,
)

private val DarkInk = SymbolInk(
    sun = Color(0xFFFFC94D),
    sunRay = Color(0xFFFFB938),
    moon = Color(0xFFF2E3A6),
    cloud = Color(0xFFE6EBF3),
    cloudBack = Color(0xFFA9B4C6),
    cloudWet = Color(0xFFC2CBD9),
    cloudEdge = null,
    rain = Color(0xFF8DB8FF),
    snow = Color(0xFFF2F6FF),
    snowEdge = null,
    bolt = Color(0xFFFFD24D),
    boltEdge = null,
    fog = Color(0xFFC2CBD9),
)

private val LightInk = SymbolInk(
    sun = Color(0xFFF5A90F),
    sunRay = Color(0xFFDB8A00),
    moon = Color(0xFFD9B23F),
    cloud = Color(0xFFD3DAE5),
    cloudBack = Color(0xFFA3AEC0),
    cloudWet = Color(0xFFB4BECD),
    cloudEdge = Color(0xFF6F7C92),
    rain = Color(0xFF2B66D0),
    snow = Color(0xFFFFFFFF),
    snowEdge = Color(0xFF6C8FC4),
    bolt = Color(0xFFF2B200),
    boltEdge = Color(0xFF9A6A00),
    fog = Color(0xFF7C889B),
)

/** The symbol inks for the current theme. */
@Composable
internal fun symbolInk(): SymbolInk =
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) DarkInk else LightInk

/**
 * A drawn weather symbol for [condition] by day or night, [size] square. With [description] it is
 * one item for a screen reader; without, it is decoration next to text that says the same.
 */
@Composable
internal fun WeatherSymbol(
    condition: Condition,
    isDay: Boolean,
    size: Dp,
    modifier: Modifier = Modifier,
    description: String? = null,
) {
    val ink = symbolInk()
    Spacer(
        modifier
            .size(size)
            .clearAndSetSemantics { if (description != null) contentDescription = description }
            .drawWithCache {
                val u = this.size.minDimension / 24f
                val parts = SymbolParts.of(condition, isDay)
                onDrawBehind { drawSymbol(parts, ink, u) }
            },
    )
}

/** What a symbol is made of; every condition maps to one combination. */
internal data class SymbolParts(
    val sun: Sky = Sky.NONE,
    val cloud: CloudKind = CloudKind.NONE,
    val fall: Fall = Fall.NONE,
) {
    enum class Sky { NONE, SUN, MOON, SMALL_SUN, SMALL_MOON }
    enum class CloudKind { NONE, SMALL, FULL, OVERCAST, WET }
    enum class Fall { NONE, DRIZZLE, RAIN, HEAVY, SNOW, SLEET, BOLT, FOG }

    companion object {
        fun of(condition: Condition, isDay: Boolean): SymbolParts {
            val small = if (isDay) Sky.SMALL_SUN else Sky.SMALL_MOON
            return when (condition) {
                Condition.CLEAR -> SymbolParts(sun = if (isDay) Sky.SUN else Sky.MOON)
                Condition.MOSTLY_CLEAR -> SymbolParts(sun = if (isDay) Sky.SUN else Sky.MOON, cloud = CloudKind.SMALL)
                Condition.PARTLY_CLOUDY -> SymbolParts(sun = small, cloud = CloudKind.FULL)
                Condition.OVERCAST -> SymbolParts(cloud = CloudKind.OVERCAST)
                Condition.FOG -> SymbolParts(cloud = CloudKind.WET, fall = Fall.FOG)
                Condition.DRIZZLE -> SymbolParts(cloud = CloudKind.WET, fall = Fall.DRIZZLE)
                Condition.RAIN -> SymbolParts(cloud = CloudKind.WET, fall = Fall.RAIN)
                Condition.HEAVY_RAIN -> SymbolParts(cloud = CloudKind.WET, fall = Fall.HEAVY)
                Condition.FREEZING_RAIN -> SymbolParts(cloud = CloudKind.WET, fall = Fall.SLEET)
                Condition.SNOW -> SymbolParts(cloud = CloudKind.WET, fall = Fall.SNOW)
                Condition.SHOWERS -> SymbolParts(sun = small, cloud = CloudKind.WET, fall = Fall.RAIN)
                Condition.SNOW_SHOWERS -> SymbolParts(sun = small, cloud = CloudKind.WET, fall = Fall.SNOW)
                Condition.THUNDER -> SymbolParts(cloud = CloudKind.WET, fall = Fall.BOLT)
            }
        }
    }
}

private fun DrawScope.drawSymbol(parts: SymbolParts, ink: SymbolInk, u: Float) {
    val wet = parts.fall != SymbolParts.Fall.NONE
    when (parts.sun) {
        SymbolParts.Sky.SUN -> if (parts.cloud == SymbolParts.CloudKind.SMALL) sun(ink, u, 10.5f, 10.5f, 4.4f) else sun(ink, u, 12f, 12f, 4.8f)
        SymbolParts.Sky.MOON -> if (parts.cloud == SymbolParts.CloudKind.SMALL) moon(ink, u, 10.5f, 10.5f, 6.4f) else moon(ink, u, 12f, 12f, 7.2f)
        SymbolParts.Sky.SMALL_SUN -> if (wet) sun(ink, u, 16.8f, 6.2f, 2.9f) else sun(ink, u, 16.2f, 7.2f, 3.4f)
        SymbolParts.Sky.SMALL_MOON -> if (wet) moon(ink, u, 16.2f, 6.4f, 5.2f) else moon(ink, u, 15.6f, 7.2f, 5.8f)
        SymbolParts.Sky.NONE -> Unit
    }
    // A cloud that rains sits higher, so what falls from it stays inside the square.
    val lift = if (wet) -3.2f else 0f
    when (parts.cloud) {
        SymbolParts.CloudKind.SMALL -> cloud(ink.cloud, ink.cloudEdge, u, dx = 6.8f, dy = 4.6f, scale = 0.55f)
        SymbolParts.CloudKind.FULL -> cloud(ink.cloud, ink.cloudEdge, u, dx = -1.4f, dy = 2.4f, scale = 0.88f)
        SymbolParts.CloudKind.OVERCAST -> {
            cloud(ink.cloudBack, ink.cloudEdge, u, dx = 3.4f, dy = -3.4f, scale = 0.72f)
            cloud(ink.cloud, ink.cloudEdge, u, dx = -0.6f, dy = 1.2f, scale = 0.92f)
        }
        SymbolParts.CloudKind.WET -> if (parts.sun == SymbolParts.Sky.NONE) {
            cloud(ink.cloudWet, ink.cloudEdge, u, dx = 0f, dy = lift, scale = 0.92f)
        } else {
            cloud(ink.cloud, ink.cloudEdge, u, dx = -1.2f, dy = lift + 0.8f, scale = 0.86f)
        }
        SymbolParts.CloudKind.NONE -> Unit
    }
    when (parts.fall) {
        SymbolParts.Fall.DRIZZLE -> drops(ink.rain, u, listOf(9f, 15f), length = 1.6f)
        SymbolParts.Fall.RAIN -> drops(ink.rain, u, listOf(7.5f, 12f, 16.5f), length = 3.2f)
        SymbolParts.Fall.HEAVY -> drops(ink.rain, u, listOf(6.5f, 10f, 13.5f, 17f), length = 4.4f)
        SymbolParts.Fall.SNOW -> flakes(ink, u, listOf(7.5f to 19.2f, 12f to 21.4f, 16.5f to 19.2f))
        SymbolParts.Fall.SLEET -> {
            drops(ink.rain, u, listOf(8.5f, 15.5f), length = 3.2f)
            flakes(ink, u, listOf(12f to 20.6f))
        }
        SymbolParts.Fall.BOLT -> bolt(ink, u)
        SymbolParts.Fall.FOG -> fog(ink.fog, u)
        SymbolParts.Fall.NONE -> Unit
    }
}

private fun DrawScope.sun(ink: SymbolInk, u: Float, cx: Float, cy: Float, r: Float) {
    val center = Offset(cx * u, cy * u)
    val inner = (r + 1.6f) * u
    val outer = (r + 3.6f) * u
    for (i in 0 until 8) {
        val a = (i * PI / 4).toFloat()
        drawLine(
            ink.sunRay,
            Offset(center.x + cos(a) * inner, center.y + sin(a) * inner),
            Offset(center.x + cos(a) * outer, center.y + sin(a) * outer),
            strokeWidth = 1.7f * u,
            cap = StrokeCap.Round,
        )
    }
    drawCircle(ink.sun, radius = r * u, center = center)
}

private fun DrawScope.moon(ink: SymbolInk, u: Float, cx: Float, cy: Float, r: Float) {
    val disc = Path().apply { addOval(Rect(Offset(cx * u, cy * u), r * u)) }
    val bite = Path().apply { addOval(Rect(Offset((cx + r * 0.62f) * u, (cy - r * 0.40f) * u), r * 0.76f * u)) }
    drawPath(Path.combine(PathOperation.Difference, disc, bite), ink.moon)
}

/** A cloud of three puffs on a flat base, drawn in a 24-unit box moved by [dx]/[dy] and scaled around its middle. */
private fun DrawScope.cloud(fill: Color, edge: Color?, u: Float, dx: Float, dy: Float, scale: Float) {
    fun x(v: Float) = (12f + (v - 12f) * scale + dx) * u
    fun y(v: Float) = (12f + (v - 12f) * scale + dy) * u
    fun r(v: Float) = v * scale * u
    // Wider than high, the biggest puff a little right of the middle: reads as a cloud even at 20 dp.
    var shape = Path().apply {
        addRoundRect(RoundRect(Rect(x(2f), y(13.4f), x(22f), y(19.6f)), CornerRadius(r(3.1f))))
    }
    for ((cx, cy, cr) in listOf(Triple(7.4f, 14.2f, 3.4f), Triple(12.8f, 11.6f, 4.9f), Triple(17.8f, 13.8f, 3.6f))) {
        val puff = Path().apply { addOval(Rect(Offset(x(cx), y(cy)), r(cr))) }
        shape = Path.combine(PathOperation.Union, shape, puff)
    }
    drawPath(shape, fill)
    if (edge != null) drawPath(shape, edge, style = Stroke(width = 1.1f * u, join = StrokeJoin.Round))
}

private fun DrawScope.drops(color: Color, u: Float, xs: List<Float>, length: Float) {
    val top = 17.6f
    for ((i, x) in xs.withIndex()) {
        val y0 = top + (if (i % 2 == 1) 1.2f else 0f)
        drawLine(
            color,
            Offset(x * u, y0 * u),
            Offset((x - length * 0.35f) * u, (y0 + length) * u),
            strokeWidth = 1.8f * u,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.flakes(ink: SymbolInk, u: Float, points: List<Pair<Float, Float>>) {
    for ((x, y) in points) {
        drawCircle(ink.snow, radius = 1.5f * u, center = Offset(x * u, y * u))
        ink.snowEdge?.let { drawCircle(it, radius = 1.5f * u, center = Offset(x * u, y * u), style = Stroke(0.9f * u)) }
    }
}

private fun DrawScope.bolt(ink: SymbolInk, u: Float) {
    val path = Path().apply {
        moveTo(13.4f * u, 15.2f * u)
        lineTo(9.6f * u, 19.6f * u)
        lineTo(12.2f * u, 19.6f * u)
        lineTo(10.6f * u, 23.2f * u)
        lineTo(15.4f * u, 17.8f * u)
        lineTo(12.8f * u, 17.8f * u)
        lineTo(14.6f * u, 15.2f * u)
        close()
    }
    drawPath(path, ink.bolt)
    ink.boltEdge?.let { drawPath(path, it, style = Stroke(width = 0.8f * u, join = StrokeJoin.Round)) }
}

private fun DrawScope.fog(color: Color, u: Float) {
    for ((y, from, to) in listOf(Triple(18.2f, 5f, 19f), Triple(21.4f, 7.5f, 16.5f))) {
        drawLine(color, Offset(from * u, y * u), Offset(to * u, y * u), strokeWidth = 1.8f * u, cap = StrokeCap.Round)
    }
}
