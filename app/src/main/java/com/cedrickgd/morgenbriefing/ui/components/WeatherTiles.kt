package com.cedrickgd.morgenbriefing.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Umbrella
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cedrickgd.morgenbriefing.data.model.HomeWeather
import com.cedrickgd.morgenbriefing.data.model.WeatherSnapshot
import com.cedrickgd.morgenbriefing.domain.Fmt
import com.cedrickgd.morgenbriefing.domain.PrecipKind
import com.cedrickgd.morgenbriefing.domain.precipKind
import com.cedrickgd.morgenbriefing.i18n.AppLanguage
import com.cedrickgd.morgenbriefing.i18n.ComponentStrings
import com.cedrickgd.morgenbriefing.i18n.LocalAppLanguage
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/** Below this visibility the "Sicht" tile takes the place of the UV index. */
private const val LOW_VISIBILITY_M = 5_000.0

internal enum class DetailKind { FEELS, RAIN, SNOW, WIND, HUMIDITY, UV, VISIBILITY, SUNRISE, SUNSET }

/** The small graphic under a tile's value, drawn from the same reading. */
internal sealed interface TileGauge {
    /** A bar filled to [fraction] (0–1); [rain] paints it in the rain blue, else in the accent. */
    data class Fill(val fraction: Float, val rain: Boolean = false) : TileGauge

    /** Wind up to [wind] and on to the gusts at [gust], both on the wind scale (0–1). */
    data class Wind(val wind: Float, val gust: Float) : TileGauge

    /** A mark at [fraction] on the UV scale 0–11+, over its five coloured bands. */
    data class Uv(val fraction: Float) : TileGauge

    /** The sun's arc from rise to set; [progress] is where it stands now, null while it is below the horizon. */
    data class Sun(val progress: Float?) : TileGauge

    /** The measured ([measured]) and the felt temperature ([felt]) as two marks on a short scale (0–1); [feltCelsius] colours the felt one. */
    data class Feels(val measured: Float, val felt: Float, val feltCelsius: Double) : TileGauge
}

/**
 * One tile of the detail grid: what is measured ([label]), the reading ([value]), a few words
 * beside it where they add something ([note]: gusts, the UV band) and the small graphic ([gauge]).
 */
internal data class DetailTile(
    val kind: DetailKind,
    val label: String,
    val value: String,
    val note: String? = null,
    val gauge: TileGauge? = null,
) {
    /** One sentence for a screen reader: "Wind, 13 km/h, Böen 30 km/h". */
    val spoken: String get() = listOfNotNull(label, value, note).joinToString(", ")
}

/**
 * The readings at home right now, in the order of the grid: felt temperature, rain (or snow) in
 * the next hours, wind, humidity, the day's UV index (the visibility instead while it is low) and
 * the next turn of the sun. Only what the snapshot really has: no gusts line without gusts, no
 * direction (the forecast carries none). Pure.
 */
internal fun detailTiles(snapshot: WeatherSnapshot, lang: AppLanguage): List<DetailTile> = buildList {
    val strings = ComponentStrings.of(lang)
    val home = snapshot.home
    val current = home.current

    // The felt temperature itself stands in the hero above; here: how far it is from the measured one.
    val delta = WeatherGauges.feelsDelta(current.temp, current.feels)
    val (measuredAt, feltAt) = WeatherGauges.feelsMarks(current.temp, current.feels)
    add(
        DetailTile(
            kind = DetailKind.FEELS,
            label = strings.feelsLabel,
            value = strings.feelsDelta(delta),
            gauge = TileGauge.Feels(measuredAt, feltAt, current.feels),
        ),
    )

    // "Schnee" on a snowy morning, "Schneeregen" when both fall: the word follows the weather codes.
    val kind = precipKind(home)
    val pop = (home.nextHours.maxOfOrNull { it.pop } ?: 0).coerceIn(0, 100)
    val falls = if (kind == PrecipKind.RAIN) DetailKind.RAIN else DetailKind.SNOW
    add(DetailTile(falls, kind.word(lang), Fmt.percent(pop, lang).keepUnits(), gauge = TileGauge.Fill(pop / 100f, rain = true)))

    val gust = current.gustKmh.takeIf { it > current.windKmh + 0.5 }
    add(
        DetailTile(
            kind = DetailKind.WIND,
            label = strings.windLabel,
            value = strings.kmh(current.windKmh.roundToInt()).keepUnits(),
            note = gust?.let { strings.gusts(it.roundToInt()).keepUnits() },
            gauge = TileGauge.Wind(WeatherGauges.windFraction(current.windKmh), WeatherGauges.windFraction(gust ?: current.windKmh)),
        ),
    )
    if (current.humidity > 0) {
        val humidity = current.humidity.coerceIn(0, 100)
        add(DetailTile(DetailKind.HUMIDITY, strings.humidityLabel, Fmt.percent(humidity, lang).keepUnits(), gauge = TileGauge.Fill(humidity / 100f)))
    }

    val visibility = current.visibilityM
    val today = current.time.trim().take(10)
    val uv = home.days.firstOrNull { it.date.trim() == today }?.uvMax
        ?: snapshot.day.uvMax.takeIf { !snapshot.day.isTomorrow }
    if (visibility != null && visibility < LOW_VISIBILITY_M) {
        add(
            DetailTile(
                DetailKind.VISIBILITY,
                strings.visibilityLabel,
                strings.km(Fmt.decimal(visibility / 1000.0, 1, lang)).keepUnits(),
                gauge = TileGauge.Fill(WeatherGauges.fraction(visibility, 0.0, WeatherGauges.VISIBILITY_TOP_M)),
            ),
        )
    } else if (uv != null) {
        val index = uv.coerceAtLeast(0.0)
        add(
            DetailTile(
                DetailKind.UV,
                strings.uvLabel,
                index.roundToInt().toString(),
                note = strings.uvBands[WeatherGauges.uvBand(index)],
                gauge = TileGauge.Uv(WeatherGauges.uvFraction(index)),
            ),
        )
    }

    sunTile(home, strings)?.let(::add)
}

/**
 * The next turn of the sun: today's sunrise while it is still dark before it, the sunset during
 * the day, and after sunset tomorrow's sunrise, never a sunset that is hours past. Its arc shows
 * where the sun stands between today's rise and set.
 */
internal fun sunTile(home: HomeWeather, strings: ComponentStrings): DetailTile? {
    val now = localTimeOf(home.current.time)
    val sunrise = parseClock(home.sunrise)
    val sunset = parseClock(home.sunset)
    val arc = TileGauge.Sun(WeatherGauges.sunProgress(now, sunrise, sunset))
    return when {
        now != null && sunrise != null && now.isBefore(sunrise) ->
            DetailTile(DetailKind.SUNRISE, strings.sunriseLabel, home.sunrise.trim(), gauge = arc)
        now != null && sunset != null && !now.isBefore(sunset) && home.sunriseTomorrow.isNotBlank() ->
            DetailTile(DetailKind.SUNRISE, strings.sunriseLabel, home.sunriseTomorrow.trim(), gauge = arc)
        home.sunset.isNotBlank() -> DetailTile(DetailKind.SUNSET, strings.sunsetLabel, home.sunset.trim(), gauge = arc.takeIf { sunrise != null })
        else -> null
    }
}

private val DetailKind.icon: ImageVector
    get() = when (this) {
        DetailKind.FEELS -> Icons.Rounded.Thermostat
        DetailKind.RAIN -> Icons.Rounded.Umbrella
        DetailKind.SNOW -> Icons.Rounded.AcUnit
        DetailKind.WIND -> Icons.Rounded.Air
        DetailKind.HUMIDITY -> Icons.Rounded.WaterDrop
        DetailKind.UV -> Icons.Rounded.WbSunny
        DetailKind.VISIBILITY -> Icons.Rounded.Visibility
        DetailKind.SUNRISE, DetailKind.SUNSET -> Icons.Rounded.WbTwilight
    }

private val TileGap = 8.dp
private val TileShape = RoundedCornerShape(16.dp)

/** Height of a bar gauge's row and of the sun's arc. */
private val BarRow = 10.dp
private val ArcRow = 30.dp

/**
 * The readings at home as a grid of quiet tiles, two to a row and all the same size: an icon and
 * what it measures, the value (with a few words beside it where they help), and at the bottom a
 * small graphic of the same reading. An odd last tile takes the whole row. Each tile is one item
 * for a screen reader ("Wind, 13 km/h, Böen 30 km/h").
 */
@Composable
fun WeatherDetailTiles(snapshot: WeatherSnapshot, modifier: Modifier = Modifier) {
    val language = LocalAppLanguage.current
    val tiles = remember(snapshot, language) { detailTiles(snapshot, language) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(TileGap)) {
        for (pair in tiles.chunked(2)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(TileGap),
            ) {
                for (tile in pair) {
                    DetailTileBox(
                        tile,
                        Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailTileBox(tile: DetailTile, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val density = LocalDensity.current
    Column(
        modifier
            .clip(TileShape)
            .background(colors.onSurface.copy(alpha = 0.06f))
            .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 12.dp)
            .clearAndSetSemantics { contentDescription = tile.spoken },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = tile.kind.icon,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                // The icon grows with the text beside it.
                modifier = Modifier.size(with(density) { 16.sp.toDp() }),
            )
            Spacer(Modifier.width(6.dp))
            // A long word in a narrow tile ("Luftfeuchte" at a large font) shrinks a little instead of losing its end.
            BasicText(
                text = tile.label,
                style = typography.labelMedium.copy(color = colors.onSurfaceVariant),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = typography.labelMedium.fontSize, stepSize = 0.5.sp),
            )
        }
        Spacer(Modifier.height(4.dp))
        BasicText(
            text = tile.value,
            style = typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, color = colors.onSurface),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = typography.titleMedium.fontSize, stepSize = 0.5.sp),
        )
        tile.note?.let { note ->
            Text(
                text = note,
                style = typography.labelSmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        val gauge = tile.gauge ?: return@Column
        // Gauges sit on the tile's floor, so two tiles of a row line up even when one has a note.
        Spacer(Modifier.weight(1f).height(8.dp))
        TileGaugeView(gauge)
    }
}

@Composable
private fun TileGaugeView(gauge: TileGauge) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f
    val track = colors.onSurface.copy(alpha = 0.10f)
    val accent = colors.primary
    val rain = rainColor()
    val halo = colors.surfaceContainerHighest
    val ink = symbolInk()
    val marker = colors.onSurface
    val faint = colors.onSurfaceVariant
    val height = if (gauge is TileGauge.Sun) ArcRow else BarRow
    Spacer(
        Modifier
            .fillMaxWidth()
            .height(height)
            .drawBehind {
                when (gauge) {
                    is TileGauge.Fill -> {
                        bar(track, 0f, 1f)
                        if (gauge.fraction > 0f) bar(if (gauge.rain) rain else accent, 0f, gauge.fraction)
                    }
                    is TileGauge.Wind -> {
                        bar(track, 0f, 1f)
                        if (gauge.gust > gauge.wind) bar(accent.copy(alpha = 0.35f), 0f, gauge.gust)
                        if (gauge.wind > 0f) bar(accent, 0f, gauge.wind)
                    }
                    is TileGauge.Uv -> uvScale(gauge.fraction, dark, halo, marker)
                    is TileGauge.Sun -> sunArc(gauge.progress, ink.sun, faint, halo)
                    is TileGauge.Feels -> feelsScale(gauge, track, faint, halo, Color(WeatherGauges.tempArgb(gauge.feltCelsius, dark)))
                }
            },
    )
}

private val BarThickness = 6.dp

/** A rounded bar from [from] to [to] (0–1 of the width), centred in the row; never shorter than it is thick. */
private fun DrawScope.bar(color: Color, from: Float, to: Float) {
    val thickness = BarThickness.toPx()
    val top = (size.height - thickness) / 2f
    val start = from * size.width
    val length = max((to - from) * size.width, thickness)
    drawRoundRect(color, Offset(start.coerceAtMost(size.width - length), top), Size(length, thickness), CornerRadius(thickness / 2f))
}

/** The WHO colours of the five UV bands, light and dark. */
private val UvDark = listOf(Color(0xFF7FD08A), Color(0xFFF2D35B), Color(0xFFFFA45C), Color(0xFFFF7468), Color(0xFFC08BF0))
private val UvLight = listOf(Color(0xFF2F9A44), Color(0xFFB89400), Color(0xFFD06A12), Color(0xFFC63A2E), Color(0xFF8A44C2))

private fun DrawScope.uvScale(fraction: Float, dark: Boolean, halo: Color, marker: Color) {
    val thickness = BarThickness.toPx()
    val top = (size.height - thickness) / 2f
    val gap = 2.dp.toPx()
    val bands = if (dark) UvDark else UvLight
    val starts = WeatherGauges.UV_BAND_STARTS.map { (it / WeatherGauges.UV_TOP).toFloat() } + 1f
    for (i in bands.indices) {
        val x0 = starts[i] * size.width + if (i == 0) 0f else gap / 2f
        val x1 = starts[i + 1] * size.width - if (i == bands.lastIndex) 0f else gap / 2f
        drawRoundRect(bands[i], Offset(x0, top), Size(x1 - x0, thickness), CornerRadius(thickness / 2f))
    }
    val center = Offset((fraction * size.width).coerceIn(thickness / 2f, size.width - thickness / 2f), size.height / 2f)
    drawCircle(halo, radius = thickness / 2f + 3.dp.toPx(), center = center)
    drawCircle(marker, radius = thickness / 2f + 1.dp.toPx(), center = center)
}

/**
 * Half an ellipse from sunrise (left) to sunset (right) over a horizon line: dashed where the sun
 * has yet to go, solid in the sun's colour behind it, and the sun as a dot where it stands. Below
 * the horizon (night) the arc stays dashed and the dot waits at the rising end.
 */
private fun DrawScope.sunArc(progress: Float?, sun: Color, faint: Color, halo: Color) {
    val pad = 6.dp.toPx()
    val base = size.height - 3.dp.toPx()
    val rx = size.width / 2f - pad
    val ry = base - 6.dp.toPx()
    val cx = size.width / 2f
    val oval = Rect(cx - rx, base - ry, cx + rx, base + ry)
    val stroke = 2.dp.toPx()
    drawLine(faint.copy(alpha = 0.5f), Offset(0f, base), Offset(size.width, base), strokeWidth = 1.dp.toPx())
    drawArc(
        color = faint.copy(alpha = 0.6f),
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = oval.topLeft,
        size = oval.size,
        style = Stroke(width = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx()))),
    )
    val p = progress ?: 0f
    if (progress != null && p > 0f) {
        val path = Path().apply { arcTo(oval, 180f, 180f * p, forceMoveTo = true) }
        drawPath(path, sun, style = Stroke(width = stroke, cap = StrokeCap.Round))
    }
    val angle = PI * (1f - p)
    val dot = Offset(cx + rx * cos(angle).toFloat(), base - ry * sin(angle).toFloat())
    drawCircle(halo, radius = 6.dp.toPx(), center = dot)
    drawCircle(if (progress != null) sun else faint, radius = 4.5.dp.toPx(), center = dot)
}

/** The measured temperature as a ring, the felt one as a dot in its temperature colour, joined by a bar. */
private fun DrawScope.feelsScale(gauge: TileGauge.Feels, track: Color, faint: Color, halo: Color, feltColor: Color) {
    bar(track, 0f, 1f)
    val thickness = BarThickness.toPx()
    val y = size.height / 2f
    val a = gauge.measured * size.width
    val b = gauge.felt * size.width
    if (abs(b - a) > 1f) {
        drawLine(feltColor.copy(alpha = 0.55f), Offset(minOf(a, b), y), Offset(maxOf(a, b), y), strokeWidth = thickness, cap = StrokeCap.Round)
    }
    drawCircle(halo, radius = thickness / 2f + 3.dp.toPx(), center = Offset(a, y))
    drawCircle(faint, radius = thickness / 2f + 1.dp.toPx(), center = Offset(a, y), style = Stroke(1.6.dp.toPx()))
    drawCircle(halo, radius = thickness / 2f + 3.dp.toPx(), center = Offset(b, y))
    drawCircle(feltColor, radius = thickness / 2f + 1.dp.toPx(), center = Offset(b, y))
}
