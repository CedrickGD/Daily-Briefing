package com.cedrickgd.morgenbriefing.ui.components

import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cedrickgd.morgenbriefing.data.BERLIN
import com.cedrickgd.morgenbriefing.domain.Fmt
import com.cedrickgd.morgenbriefing.domain.HourColumn
import com.cedrickgd.morgenbriefing.domain.WeatherOutlook
import com.cedrickgd.morgenbriefing.domain.capitalizeFirst
import com.cedrickgd.morgenbriefing.i18n.AppLanguage
import com.cedrickgd.morgenbriefing.i18n.ComponentStrings
import com.cedrickgd.morgenbriefing.i18n.LocalAppLanguage
import kotlinx.coroutines.delay
import java.time.ZonedDateTime
import java.time.format.TextStyle as DateTextStyle
import kotlin.math.max
import kotlin.math.roundToInt

/** A column is at least this wide; wider when its texts need it (large fonts). */
private val COLUMN_MIN = 52.dp

/** Room around the widest text of a column. */
private val COLUMN_TEXT_PAD = 14.dp

/** Height of the band the curve moves in; the temperature rides above its dot. */
private val CURVE_BAND = 26.dp
private val DOT_RADIUS = 3.dp
private val NOW_DOT_RADIUS = 5.dp
private val LABEL_GAP = 5.dp

/** The blue of rain numbers and drops: readable on the glass in both themes. */
@Composable
internal fun rainColor(): Color =
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) Color(0xFF9DC1FA) else Color(0xFF2B5FB4)

/**
 * A horizontal drag on the strip never becomes a page change: what the strip cannot scroll itself
 * (at its first and last hour) stops here instead of reaching the pager around "Heute".
 */
private val KeepHorizontalDrags = object : NestedScrollConnection {
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
        Offset(available.x, 0f)

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity = Velocity(available.x, 0f)
}

/** "17:00", or "5 pm" where the interface language counts the day in two halves. */
internal fun hourLabel(hour: Int, lang: AppLanguage): String =
    if (lang == AppLanguage.EN) Fmt.hour(hour, lang) else "%02d:00".format(hour)

/** What the top of a column says: "Jetzt", the weekday where a new day begins ("Sa."), else the hour. */
internal fun columnLabel(column: HourColumn, lang: AppLanguage): String = when {
    column.isNow -> ComponentStrings.of(lang).nowLabel
    column.newDay != null -> column.newDay.dayOfWeek.getDisplayName(DateTextStyle.SHORT, lang.locale).capitalizeFirst()
    else -> hourLabel(column.hour, lang)
}

/** One column for a screen reader: "Samstag, 0 Uhr 3°, Regen 40 Prozent, bedeckt". */
internal fun columnSpoken(column: HourColumn, lang: AppLanguage): String {
    val strings = ComponentStrings.of(lang)
    val temp = Fmt.temp(column.temp)
    val rain = column.pop.takeIf { it > 0 }
    val time = if (column.isNow) {
        "${strings.nowLabel} $temp" + (rain?.let { ", ${strings.rainChance(it)}" } ?: "")
    } else {
        strings.chartPoint(column.hour, temp, rain)
    }
    return listOfNotNull(
        column.newDay?.dayOfWeek?.getDisplayName(DateTextStyle.FULL, lang.locale)?.capitalizeFirst(),
        time,
        column.condition.labelFor(column.isDay, lang),
    ).joinToString(", ")
}

/**
 * The hours from now on as one row you slide sideways: per hour its time, the weather, the
 * temperature and, when there is one, the chance of rain. The temperatures sit on a line that
 * runs through all columns, so the row is the day's curve; sliding it is how you read on.
 *
 * The row runs from one edge of the card to the other and starts on the card's text edge
 * ([edge]). It snaps to whole columns and keeps horizontal drags to itself. Every column is one
 * item for a screen reader.
 */
@Composable
fun HourStrip(hours: List<HourColumn>, edge: Dp, modifier: Modifier = Modifier) {
    if (hours.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val language = LocalAppLanguage.current
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer(cacheSize = 64)
    val rain = rainColor()

    val hourStyle = typography.labelMedium.copy(color = colors.onSurfaceVariant, letterSpacing = 0.sp)
    val markedStyle = hourStyle.copy(color = colors.onSurface, fontWeight = FontWeight.SemiBold)
    val tempStyle = typography.titleSmall.copy(color = colors.onSurface, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp)
    val rainStyle = typography.labelSmall.copy(color = rain, letterSpacing = 0.sp)

    val anyRain = remember(hours) { hours.any { it.pop > 0 } }
    val temps: List<TextLayoutResult> = remember(hours, tempStyle, measurer) {
        hours.map { measurer.measure(Fmt.temp(it.temp), tempStyle, maxLines = 1) }
    }
    val labels = remember(hours, language) { hours.map { columnLabel(it, language) } }

    // One width for every column, in whole pixels so the curve's slices meet without a seam.
    val columnPx = remember(hours, labels, temps, hourStyle, markedStyle, rainStyle, density) {
        with(density) {
            val widestLabel = labels.indices.maxOf { i ->
                val style = if (hours[i].isNow || hours[i].newDay != null) markedStyle else hourStyle
                measurer.measure(labels[i], style, maxLines = 1).size.width
            }
            val widestRain = if (anyRain) {
                measurer.measure(Fmt.percent(100, language), rainStyle, maxLines = 1).size.width + 12.dp.roundToPx()
            } else {
                0
            }
            val widest = max(max(widestLabel, widestRain), temps.maxOf { it.size.width })
            max(COLUMN_MIN.roundToPx(), widest + COLUMN_TEXT_PAD.roundToPx())
        }
    }
    val columnWidth = with(density) { columnPx.toDp() }

    val tempHeight = temps.maxOf { it.size.height }
    val bandTopPx = with(density) { tempHeight + LABEL_GAP.toPx() + NOW_DOT_RADIUS.toPx() }
    val bandPx = with(density) { CURVE_BAND.toPx() }
    val bandHeight = with(density) { (bandTopPx + bandPx + NOW_DOT_RADIUS.toPx() + 2.dp.toPx()).toDp() }

    // The line through all columns, in the strip's own coordinates (x from the first column's left edge).
    val ys = remember(hours, bandTopPx, bandPx) {
        val levels = WeatherOutlook.curveLevels(hours.map { it.temp })
        FloatArray(levels.size) { bandTopPx + (1f - levels[it]) * bandPx }
    }
    val line = remember(ys, columnPx) {
        val xs = FloatArray(ys.size) { it * columnPx + columnPx / 2f }
        CurveMath.smoothPath(xs, ys, CurveMath.monotoneTangents(xs, ys), Path())
    }

    val listState = rememberLazyListState()
    val lineColor = colors.primary
    val markFill = colors.onSurface.copy(alpha = 0.07f)
    val dayLine = colors.onSurface.copy(alpha = 0.14f)
    val dotHalo = colors.surface

    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .nestedScroll(KeepHorizontalDrags)
            // Hours leave the card softly: the strip fades out over the card's inset on both sides.
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                val fade = edge.toPx()
                drawRect(
                    brush = Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), startX = 0f, endX = fade),
                    size = Size(fade, size.height),
                    blendMode = BlendMode.DstIn,
                )
                drawRect(
                    brush = Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), startX = size.width - fade, endX = size.width),
                    topLeft = Offset(size.width - fade, 0f),
                    size = Size(fade, size.height),
                    blendMode = BlendMode.DstIn,
                )
            },
        state = listState,
        contentPadding = PaddingValues(horizontal = edge),
        flingBehavior = rememberSnapFlingBehavior(listState, SnapPosition.Start),
    ) {
        itemsIndexed(hours, key = { _, column -> column.time.toString() }) { index, column ->
            val marked = column.isNow || column.newDay != null
            Column(
                modifier = Modifier
                    .width(columnWidth)
                    .drawBehind {
                        if (column.isNow) {
                            drawRoundRect(markFill, cornerRadius = CornerRadius(14.dp.toPx()))
                        }
                        if (column.newDay != null && index > 0) {
                            drawLine(
                                color = dayLine,
                                start = Offset(0f, 4.dp.toPx()),
                                end = Offset(0f, size.height - 4.dp.toPx()),
                                strokeWidth = 1.dp.toPx(),
                            )
                        }
                    }
                    .padding(top = 10.dp, bottom = 6.dp)
                    .clearAndSetSemantics { contentDescription = columnSpoken(column, language) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = labels[index],
                    style = if (marked) markedStyle else hourStyle,
                    color = if (column.newDay != null && !column.isNow) colors.primary else if (marked) colors.onSurface else colors.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
                Spacer(Modifier.height(8.dp))
                Emoji(column.condition.emoji(column.isDay), size = 20.sp)
                Spacer(Modifier.height(6.dp))
                Spacer(
                    Modifier
                        .fillMaxWidth()
                        .height(bandHeight)
                        .drawBehind {
                            val center = Offset(size.width / 2f, ys[index])
                            // This column's slice of the one line through the strip.
                            clipRect {
                                translate(left = -index * size.width) {
                                    drawPath(
                                        path = line,
                                        color = lineColor,
                                        alpha = 0.75f,
                                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                                    )
                                }
                            }
                            if (column.isNow) {
                                drawCircle(dotHalo, radius = NOW_DOT_RADIUS.toPx() + 2.dp.toPx(), center = center)
                                drawCircle(lineColor, radius = NOW_DOT_RADIUS.toPx(), center = center)
                            } else {
                                drawCircle(lineColor, radius = DOT_RADIUS.toPx(), center = center)
                            }
                            val label = temps[index]
                            drawText(
                                label,
                                topLeft = Offset(
                                    ((size.width - label.size.width) / 2f).roundToInt().toFloat(),
                                    center.y - NOW_DOT_RADIUS.toPx() - LABEL_GAP.toPx() - label.size.height,
                                ),
                            )
                        },
                )
                if (anyRain) {
                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.height(with(density) { 16.sp.toDp() }), contentAlignment = Alignment.Center) {
                        if (column.pop > 0) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.WaterDrop,
                                    contentDescription = null,
                                    tint = rain,
                                    modifier = Modifier.size(with(density) { 10.sp.toDp() }),
                                )
                                Spacer(Modifier.width(2.dp))
                                Text(text = Fmt.percent(column.pop, language).keepUnits(), style = rainStyle, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Current Berlin time, refreshed at every full minute while on screen. */
@Composable
internal fun rememberBerlinMinute(): State<ZonedDateTime> =
    produceState(initialValue = ZonedDateTime.now(BERLIN)) {
        while (true) {
            val current = ZonedDateTime.now(BERLIN)
            value = current
            delay(((60 - current.second) * 1_000L).coerceAtLeast(1_000L))
        }
    }
