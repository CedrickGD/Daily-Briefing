package com.cedrickgd.morgenbriefing.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cedrickgd.morgenbriefing.domain.Condition
import com.cedrickgd.morgenbriefing.domain.DayRow
import com.cedrickgd.morgenbriefing.domain.Fmt
import com.cedrickgd.morgenbriefing.domain.capitalizeFirst
import com.cedrickgd.morgenbriefing.i18n.AppLanguage
import com.cedrickgd.morgenbriefing.i18n.ComponentStrings
import com.cedrickgd.morgenbriefing.i18n.LocalAppLanguage
import java.time.format.TextStyle as DateTextStyle
import kotlin.math.max

/** The range bar is left out where it would get less room than this (narrow screen, large font). */
private val BAR_MIN = 40.dp

/** "Heute" for the first row, else the short weekday ("Sa."). */
internal fun dayLabel(row: DayRow, lang: AppLanguage): String =
    if (row.isToday) {
        ComponentStrings.of(lang).today
    } else {
        row.date.dayOfWeek.getDisplayName(DateTextStyle.SHORT, lang.locale).capitalizeFirst()
    }

/** One day for a screen reader: "Samstag, bedeckt, -2° bis 3°, Regen 40 Prozent". */
internal fun daySpoken(row: DayRow, lang: AppLanguage): String {
    val strings = ComponentStrings.of(lang)
    return listOfNotNull(
        if (row.isToday) strings.today else row.date.dayOfWeek.getDisplayName(DateTextStyle.FULL, lang.locale).capitalizeFirst(),
        Condition.fromCode(row.code).labelFor(true, lang),
        strings.tempRange(Fmt.temp(row.minTemp), Fmt.temp(row.maxTemp)),
        row.maxPop.takeIf { it > 0 }?.let(strings::rainChance),
    ).joinToString(", ")
}

/**
 * The days ahead as a list: the weekday, the weather, the chance of rain where there is one, and
 * the day's lowest and highest temperature on either side of a bar. All bars share one scale, so
 * a glance down the list shows which day is the warm one; the bar takes the colours of its
 * temperatures (cold blue to warm amber, the same degree always the same colour), and today's
 * bar carries a dot for the temperature [now]. Columns line up: every text has the width of the
 * widest of its kind. Each row is one item for a screen reader.
 */
@Composable
fun DayList(rows: List<DayRow>, modifier: Modifier = Modifier, now: Double? = null) {
    if (rows.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f
    val scaleLow = remember(rows) { rows.minOf { it.minTemp } }
    val scaleHigh = remember(rows) { rows.maxOf { it.maxTemp } }
    // The scale's colours, sampled along the track: a bar shows the stretch of them its day covers.
    val scaleColors = remember(scaleLow, scaleHigh, dark) {
        List(7) { i ->
            val t = scaleLow + (scaleHigh - scaleLow) * i / 6.0
            Color(WeatherGauges.tempArgb(t, dark))
        }
    }
    val typography = MaterialTheme.typography
    val language = LocalAppLanguage.current
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer(cacheSize = 32)
    val rain = rainColor()

    val dayStyle = typography.bodyMedium.copy(color = colors.onSurface)
    val tempStyle = typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
    val rainStyle = typography.labelMedium.copy(color = rain, letterSpacing = 0.sp)
    val anyRain = remember(rows) { rows.any { it.maxPop > 0 } }

    fun widest(texts: List<String>, style: androidx.compose.ui.text.TextStyle) =
        with(density) { texts.maxOf { measurer.measure(it, style, maxLines = 1).size.width }.toDp() + 1.dp }

    val dayWidth = remember(rows, language, dayStyle) { widest(rows.map { dayLabel(it, language) }, dayStyle) }
    val tempWidth = remember(rows, tempStyle) {
        widest(rows.flatMap { listOf(Fmt.temp(it.minTemp), Fmt.temp(it.maxTemp)) }, tempStyle)
    }
    val dropSize = with(density) { 11.sp.toDp() }
    val rainWidth = remember(rows, language, rainStyle) {
        if (anyRain) widest(listOf(Fmt.percent(100, language).keepUnits()), rainStyle) + dropSize + 2.dp else 0.dp
    }
    val emojiWidth = with(density) { 26.sp.toDp() }
    val symbolSize = with(density) { 22.sp.toDp() }

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val fixed = dayWidth + 10.dp + emojiWidth + (if (anyRain) 6.dp + rainWidth else 0.dp) + 12.dp + tempWidth * 2
        val showBar = maxWidth - fixed - 20.dp >= BAR_MIN
        Column {
            for (row in rows) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 40.dp)
                        .clearAndSetSemantics { contentDescription = daySpoken(row, language) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = dayLabel(row, language),
                        style = dayStyle,
                        fontWeight = if (row.isToday) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.width(dayWidth),
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.width(emojiWidth), contentAlignment = Alignment.Center) {
                        WeatherSymbol(Condition.fromCode(row.code), isDay = true, size = symbolSize)
                    }
                    if (anyRain) {
                        Spacer(Modifier.width(6.dp))
                        Row(Modifier.width(rainWidth), verticalAlignment = Alignment.CenterVertically) {
                            if (row.maxPop > 0) {
                                Icon(Icons.Rounded.WaterDrop, contentDescription = null, tint = rain, modifier = Modifier.size(dropSize))
                                Spacer(Modifier.width(2.dp))
                                Text(text = Fmt.percent(row.maxPop, language).keepUnits(), style = rainStyle, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    if (!showBar) Spacer(Modifier.weight(1f))
                    Text(
                        text = Fmt.temp(row.minTemp),
                        style = tempStyle,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.width(tempWidth),
                    )
                    if (showBar) {
                        val track = colors.onSurface.copy(alpha = 0.10f)
                        val halo = colors.surfaceContainerHighest
                        val dot = colors.onSurface
                        val nowAt = now?.takeIf { row.isToday }?.let { WeatherGauges.fraction(it, scaleLow, scaleHigh) }
                        Spacer(
                            Modifier
                                .weight(1f)
                                .height(40.dp)
                                .drawBehind {
                                    val inset = 10.dp.toPx()
                                    val thickness = 6.dp.toPx()
                                    val width = size.width - 2 * inset
                                    val top = (size.height - thickness) / 2f
                                    val corner = CornerRadius(thickness / 2f)
                                    drawRoundRect(track, Offset(inset, top), Size(width, thickness), corner)
                                    // A day whose range is tiny still shows as a dot of the bar's thickness.
                                    val length = max((row.barEnd - row.barStart) * width, thickness)
                                    val start = (row.barStart * width).coerceAtMost(width - length)
                                    drawRoundRect(
                                        brush = Brush.horizontalGradient(scaleColors, startX = inset, endX = inset + width),
                                        topLeft = Offset(inset + start, top),
                                        size = Size(length, thickness),
                                        cornerRadius = corner,
                                    )
                                    if (nowAt != null) {
                                        val center = Offset(inset + nowAt * width, size.height / 2f)
                                        drawCircle(halo, radius = thickness / 2f + 2.5.dp.toPx(), center = center)
                                        drawCircle(dot, radius = thickness / 2f + 0.5.dp.toPx(), center = center)
                                    }
                                },
                        )
                    } else {
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = Fmt.temp(row.maxTemp),
                        style = tempStyle,
                        color = colors.onSurface,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.width(tempWidth),
                    )
                }
            }
        }
    }
}
