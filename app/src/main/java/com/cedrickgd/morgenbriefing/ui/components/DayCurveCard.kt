package com.cedrickgd.morgenbriefing.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cedrickgd.morgenbriefing.data.model.DayWeather
import com.cedrickgd.morgenbriefing.data.model.HourPoint
import com.cedrickgd.morgenbriefing.data.model.WeatherSnapshot
import com.cedrickgd.morgenbriefing.domain.Fmt
import com.cedrickgd.morgenbriefing.domain.condition
import com.cedrickgd.morgenbriefing.domain.precipKind
import com.cedrickgd.morgenbriefing.i18n.AppLanguage
import com.cedrickgd.morgenbriefing.i18n.ComponentStrings
import com.cedrickgd.morgenbriefing.i18n.LocalAppLanguage
import com.cedrickgd.morgenbriefing.ui.glass.decorativeMotion
import com.cedrickgd.morgenbriefing.ui.theme.OverlineLetterSpacing
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private val BERLIN: ZoneId = ZoneId.of("Europe/Berlin")

/** A screen reader hears the rain of an hour from this probability on. */
private const val POP_SPOKEN_FROM = 30

/** The curve never exaggerates small swings: at least this many degrees span the chart. */
private const val MIN_TEMP_RANGE = 6.0

/** How long a picked hour stays after the finger lifts, before the scrubber glides back. */
internal const val SCRUB_HOLD_MS = 2_500L

/** The readout's second line gets two lines from this font scale on, or below this screen width. */
private const val ROOMY_FONT_SCALE = 1.15f
private const val NARROW_SCREEN_DP = 360

/**
 * The day window of the expanded weather card on "Heute" (the card is the caller's): the overline
 * "LEIPZIG · 10–18 UHR", the readout of one hour and the chart you drag across.
 *
 * The chart is one Canvas on the card's text edge: the first hour starts where the text starts,
 * the last ends where it ends. It draws a smooth, non-overshooting temperature line over a soft
 * fill, marks only the warmest and the coldest hour, shows one emoji per stretch of the same
 * weather, low rain bars and every second or third hour on the axis. Everything else is in the
 * scrubber: drag across the chart (or tap an hour) and the readout above names that hour's
 * temperature, condition, rain and wind. A short while after letting go it glides back to "jetzt",
 * or to the warmest hour while the window is not running.
 */
@Composable
fun DayCurveSection(snapshot: WeatherSnapshot, modifier: Modifier = Modifier) {
    val day = snapshot.day
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val hours = remember(day.hours) { day.hours.sortedBy { it.time } }
    val language = LocalAppLanguage.current
    val strings = ComponentStrings.of(language)

    Column(modifier.fillMaxWidth()) {
        Text(
            text = strings.dayCurveTitle(day.place.name, day.startHour, day.endHour, day.isTomorrow).uppercase(language.locale),
            style = typography.labelMedium.copy(letterSpacing = OverlineLetterSpacing),
            color = colors.onSurfaceVariant,
            // Large font sizes: a second line instead of losing "UHR" silently.
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(8.dp))

        if (hours.size < 2) {
            Text(text = strings.noHourlyValues, style = typography.bodyMedium, color = colors.onSurfaceVariant)
            return@Column
        }

        val now by rememberBerlinMinute()
        val nowIndex = remember(day, hours, now) { nowFraction(day, hours, now) }
        val marks = remember(hours) { CurveMath.extremes(hours.map { it.temp }) }
        // At rest the scrubber stands on "jetzt", or on the warmest hour of a window that is not running.
        val restIndex = nowIndex?.toInt() ?: marks.first
        val scrub = remember(day.date, day.isTomorrow, hours.size) { DayScrubState(hours.size) }
        LaunchedEffect(scrub, scrub.picked, scrub.dragging, scrub.held) {
            if (scrub.returns) {
                delay(SCRUB_HOLD_MS)
                scrub.rest()
            }
        }
        val shown = hours[(scrub.picked ?: restIndex).coerceIn(0, hours.lastIndex)]

        HourReadout(hour = shown, hours = hours, language = language)
        Spacer(Modifier.height(4.dp))
        DayCurveChart(
            day = day,
            hours = hours,
            nowIndex = nowIndex,
            restIndex = restIndex,
            marks = marks,
            scrub = scrub,
            shown = shown,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * What the scrubber of the day chart points at. [picked] is the hour under the finger (null: at
 * rest). An hour picked by touch goes back to rest a moment after the finger lifts ([returns]); one
 * chosen with a screen reader or the keyboard stays ([held]), since nothing should change on its
 * own while someone listens to it.
 */
@Stable
internal class DayScrubState(private val count: Int) {
    var picked by mutableStateOf<Int?>(null)
        private set
    var dragging by mutableStateOf(false)
        private set
    var held by mutableStateOf(false)
        private set

    /** The picked hour may glide back to rest now. */
    val returns: Boolean get() = picked != null && !dragging && !held

    /** The finger is on hour [index]; true when that is a new hour (worth a haptic tick). */
    fun drag(index: Int): Boolean {
        dragging = true
        held = false
        return pick(index)
    }

    /** The finger lifted (or the gesture was taken away). */
    fun release() {
        dragging = false
    }

    /** A tap on hour [index]; true when that is a new hour. */
    fun tap(index: Int): Boolean {
        dragging = false
        held = false
        return pick(index)
    }

    /** Chosen with a screen reader or the keyboard: stays until something else is chosen. */
    fun choose(index: Int): Boolean {
        held = true
        return pick(index)
    }

    /** One hour back or forward from the shown one ([rest] while nothing is picked). */
    fun step(delta: Int, rest: Int): Boolean = choose((picked ?: rest) + delta)

    fun rest() {
        picked = null
        held = false
    }

    private fun pick(index: Int): Boolean {
        val next = index.coerceIn(0, max(count - 1, 0))
        if (next == picked) return false
        picked = next
        return true
    }
}

/**
 * How many lines the readout's detail line ("Regen 10 % · Wind 12 km/h") always takes: two on a
 * narrow screen or with a large font, so scrubbing from a short to a long value never changes the
 * card's height.
 */
internal fun readoutDetailLines(screenWidthDp: Int, fontScale: Float): Int =
    if (screenWidthDp < NARROW_SCREEN_DP || fontScale > ROOMY_FONT_SCALE) 2 else 1

/** "Regen 10 % · Wind 12 km/h" for one hour; the word follows the window's weather (snow, sleet). */
internal fun hourDetail(hour: HourPoint, hours: List<HourPoint>, lang: AppLanguage): String {
    val kind = precipKind(hours.map { it.condition })
    val rain = "${kind.word(lang)} ${Fmt.percent(hour.pop.coerceIn(0, 100), lang)}"
    val wind = ComponentStrings.of(lang).wind(hour.windKmh.roundToInt())
    return "$rain · $wind".keepUnits()
}

/** The readout for a screen reader: "15 Uhr 21°, Regen 60 Prozent, sonnig, Wind 12 km/h". */
internal fun hourSpoken(hour: HourPoint, lang: AppLanguage): String {
    val strings = ComponentStrings.of(lang)
    return listOf(
        strings.chartPoint(hour.hour, Fmt.temp(hour.temp), hour.pop.takeIf { it >= POP_SPOKEN_FROM }),
        hour.condition.labelFor(hour.isDay, lang),
        strings.wind(hour.windKmh.roundToInt()),
    ).joinToString(", ")
}

/**
 * The hour the scrubber points at, in words and numbers: the condition, the temperature in the
 * app's serif, "14 Uhr · sonnig" and the rain and wind of that hour. Its size never changes while
 * scrubbing: the temperature reserves the width of the window's widest value and the detail line a
 * fixed number of lines. Silent for screen readers; the chart below speaks the same hour.
 */
@Composable
private fun HourReadout(hour: HourPoint, hours: List<HourPoint>, language: AppLanguage) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val condition = hour.condition
    val tempStyle = TextStyle(
        fontFamily = FontFamily.Serif,
        fontSize = 28.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.3).sp,
    )
    val widest = remember(hours) { hours.map { Fmt.temp(it.temp) }.maxByOrNull { it.length }.orEmpty() }
    val detailLines = readoutDetailLines(LocalConfiguration.current.screenWidthDp, LocalDensity.current.fontScale)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Emoji(condition.emoji(hour.isDay), size = 24.sp)
        Spacer(Modifier.width(8.dp))
        Box(contentAlignment = Alignment.CenterStart) {
            Text(text = widest, style = tempStyle, maxLines = 1, modifier = Modifier.alpha(0f))
            Text(text = Fmt.temp(hour.temp), style = tempStyle, color = colors.onSurface, maxLines = 1)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = "${Fmt.hour(hour.hour, language)} · ${condition.labelFor(hour.isDay, language)}",
                style = typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = hourDetail(hour, hours, language),
                style = typography.bodySmall,
                color = colors.onSurfaceVariant,
                minLines = detailLines,
                maxLines = detailLines,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private class ChartLabels(
    val high: TextLayoutResult,
    val low: TextLayoutResult?,
    val hours: List<TextLayoutResult>,
    val thumbHours: List<TextLayoutResult>,
    val thumbNow: TextLayoutResult,
    val emojis: List<TextLayoutResult>,
) {
    val labelHeight: Int get() = max(high.size.height, low?.size?.height ?: 0)
    val thumbTextWidth: Int get() = max(thumbNow.size.width, thumbHours.maxOf { it.size.width })
    val thumbTextHeight: Int get() = max(thumbNow.size.height, thumbHours.maxOf { it.size.height })
}

/**
 * Room between two hour labels on the axis: on a phone every second hour is named (10 · 12 · 14 …),
 * on a wide window every hour. The hours in between are the scrubber's.
 */
private val AXIS_LABEL_GAP = 36.dp

private val THUMB_PAD_H = 8.dp
private val THUMB_PAD_V = 3.dp

@Composable
private fun DayCurveChart(
    day: DayWeather,
    hours: List<HourPoint>,
    nowIndex: Float?,
    restIndex: Int,
    marks: Pair<Int, Int?>,
    scrub: DayScrubState,
    shown: HourPoint,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val dark = colors.background.luminance() < 0.5f
    val primary = colors.primary
    val onPrimary = colors.onPrimary
    // Markers are filled with the glass tint so the line seems to pass behind them.
    val cardColor = colors.surface
    val rainBar = if (dark) Color(0xFF6EA0F0) else Color(0xFF4C84D9)

    val measurer = rememberTextMeasurer(cacheSize = 48)
    // The two marked temperatures speak in the app's serif, like every big number.
    val markStyle = TextStyle(
        color = colors.onSurface,
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
    )
    val hourStyle = typography.labelSmall.copy(color = colors.onSurfaceVariant, letterSpacing = 0.sp)
    val thumbStyle = typography.labelSmall.copy(color = onPrimary, fontWeight = FontWeight.SemiBold, letterSpacing = 0.2.sp)
    val emojiStyle = TextStyle(fontSize = 16.sp)

    val language = LocalAppLanguage.current
    val strings = ComponentStrings.of(language)
    val runs = remember(hours) { CurveMath.runs(hours.map { it.condition.emoji(it.isDay) }) }
    val labels = remember(hours, marks, runs, markStyle, hourStyle, thumbStyle, measurer, language) {
        ChartLabels(
            high = measurer.measure(Fmt.temp(hours[marks.first].temp), markStyle),
            low = marks.second?.let { measurer.measure(Fmt.temp(hours[it].temp), markStyle) },
            hours = hours.map { measurer.measure(it.hour.toString(), hourStyle) },
            thumbHours = hours.map { measurer.measure(it.hour.toString(), thumbStyle) },
            thumbNow = measurer.measure(strings.now, thumbStyle),
            emojis = runs.map { run ->
                val first = hours[run.first]
                measurer.measure(EmojiSupport.display(first.condition.emoji(first.isDay)), emojiStyle)
            },
        )
    }

    val density = LocalDensity.current
    val bands = remember(labels, density) {
        with(density) {
            CurveMath.chartBands(
                emojiHeight = labels.emojis.maxOf { it.size.height }.toFloat(),
                labelHeight = labels.labelHeight.toFloat(),
                axisHeight = max(labels.thumbTextHeight + 2 * THUMB_PAD_V.toPx(), labels.hours.maxOf { it.size.height }.toFloat()),
                dp = 1.dp.toPx(),
            )
        }
    }
    val height = with(density) { bands.height.toDp() }

    val description = remember(day, hours, marks, language) { chartDescription(day, hours, marks, language) }
    val spoken = remember(shown, language) { hourSpoken(shown, language) }

    // Draw-in once per day window; remembered across recompositions and list recycling.
    val still = motionDisabled()
    val drawKey = "${day.place.name}|${day.date}|${day.isTomorrow}"
    var played by rememberSaveable(drawKey) { mutableStateOf(false) }
    val reveal = remember(drawKey) { Animatable(if (played || still) 1f else 0f) }
    LaunchedEffect(drawKey) {
        if (reveal.value < 1f) reveal.animateTo(1f, tween(durationMillis = 900, easing = Emphasized))
        played = true
    }

    // Where the scrubber stands, as a fractional hour index. It springs from hour to hour; with
    // reduced motion and with light effects it jumps.
    val jump = still || !decorativeMotion()
    val target = scrub.picked?.toFloat() ?: nowIndex ?: restIndex.toFloat()
    val position = remember(drawKey) { Animatable(target) }
    LaunchedEffect(target, jump) {
        if (jump) {
            position.snapTo(target)
        } else {
            position.animateTo(target, spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium))
        }
    }

    val haptics = LocalHapticFeedback.current
    // One light tick per hour; the system's touch-feedback setting decides whether it is felt.
    val tick = { haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick) }
    var focused by remember { mutableStateOf(false) }
    val last = hours.lastIndex

    Spacer(
        modifier
            .height(height)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .onKeyEvent { event ->
                val delta = when (event.key) {
                    Key.DirectionLeft -> -1
                    Key.DirectionRight -> 1
                    else -> 0
                }
                if (delta != 0 && event.type == KeyEventType.KeyDown) scrub.step(delta, restIndex)
                delta != 0
            }
            .semantics {
                contentDescription = description
                stateDescription = spoken
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = (scrub.picked ?: restIndex).toFloat(),
                    range = 0f..last.toFloat(),
                    steps = max(last - 1, 0),
                )
                setProgress { value ->
                    scrub.choose(value.roundToInt())
                    true
                }
            }
            // A horizontal drag belongs to the scrubber: it is consumed here, so neither the pager
            // (Heute ↔ Einstellungen) nor the page's scroll sees it. A vertical drag is left alone
            // and scrolls the page as everywhere else.
            .pointerInput(scrub, hours.size) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    fun hourAt(x: Float) = CurveMath.indexAt(x, hours.size, size.width.toFloat(), 0f)
                    val start = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                    if (start != null) {
                        try {
                            if (scrub.drag(hourAt(start.position.x))) tick()
                            horizontalDrag(start.id) { change ->
                                change.consume()
                                if (scrub.drag(hourAt(change.position.x))) tick()
                            }
                        } finally {
                            scrub.release()
                        }
                    } else {
                        val up = currentEvent.changes.firstOrNull { it.id == down.id }
                        // Lifted without moving: a tap picks the hour under it.
                        if (up != null && !up.pressed && !up.isConsumed &&
                            (up.position - down.position).getDistance() <= viewConfiguration.touchSlop
                        ) {
                            if (scrub.tap(hourAt(up.position.x))) tick()
                        }
                    }
                }
            }
            .drawWithCache {
                val n = hours.size
                val xs = CurveMath.pointXs(n, size.width, 0f)
                val step = xs[1] - xs[0]
                fun labelX(center: Float, labelWidth: Float) = CurveMath.labelLeft(center, labelWidth, size.width, 0f)

                val curveTop = bands.curveTop
                val curveBottom = bands.curveBottom
                val plotBottom = bands.plotBottom

                val minT = hours.minOf { it.temp }
                val maxT = hours.maxOf { it.temp }
                val range = max(maxT - minT, MIN_TEMP_RANGE)
                val lowEdge = (minT + maxT) / 2.0 - range / 2.0
                val ys = FloatArray(n) { i ->
                    (curveBottom - ((hours[i].temp - lowEdge) / range) * (curveBottom - curveTop)).toFloat()
                }
                val tangents = CurveMath.monotoneTangents(xs, ys)
                val line = CurveMath.smoothPath(xs, ys, tangents)
                val fill = Path().apply {
                    addPath(line)
                    lineTo(xs.last(), plotBottom)
                    lineTo(xs.first(), plotBottom)
                    close()
                }
                val fillBrush = Brush.verticalGradient(
                    listOf(primary.copy(alpha = 0.22f), primary.copy(alpha = 0f)),
                    startY = curveTop,
                    endY = plotBottom,
                )
                val measure = PathMeasure().apply { setPath(line, false) }
                val lineLength = measure.length
                val segment = Path()
                val lineStroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                val ringStroke = Stroke(width = 2.dp.toPx())
                val markRadius = CurveMath.MARKER_RADIUS_DP.dp.toPx()
                val markGap = CurveMath.MARKER_GAP_DP.dp.toPx()
                val revealSoftness = 12.dp.toPx()

                val barMax = CurveMath.BAR_MAX_DP.dp.toPx()
                val barWidth = min(step * 0.45f, 12.dp.toPx())
                val barCorner = CornerRadius(barWidth / 2f)

                val widestHour = labels.hours.maxOf { it.size.width }
                val ticks = CurveMath.labelIndices(n, CurveMath.labelStride(n, step, widestHour + AXIS_LABEL_GAP.toPx()))

                val emojiCenters = FloatArray(runs.size) { (xs[runs[it].first] + xs[runs[it].last]) / 2f }
                val emojiWidth = labels.emojis.maxOf { it.size.width }
                val emojiShown = CurveMath.thinned(emojiCenters, emojiWidth + 12.dp.toPx())

                val nowX = nowIndex?.let { it * step }
                val nowY = nowX?.let { CurveMath.valueAt(it, xs, ys, tangents) }

                val thumbSize = Size(
                    labels.thumbTextWidth + 2 * THUMB_PAD_H.toPx(),
                    labels.thumbTextHeight + 2 * THUMB_PAD_V.toPx(),
                )
                val thumbTop = bands.axisTop + (size.height - bands.axisTop - thumbSize.height) / 2f
                val thumbCorner = CornerRadius(thumbSize.height / 2f)
                val focusStroke = Stroke(width = 2.dp.toPx())
                val focusOut = 6.dp.toPx()

                onDrawBehind {
                    val p = reveal.value
                    val revealX = size.width * p
                    fun appear(x: Float) = ((revealX - x) / revealSoftness + 1f).coerceIn(0f, 1f)
                    // The scrubber fades in as the draw-in ends.
                    val late = ((p - 0.8f) / 0.2f).coerceIn(0f, 1f)
                    val pos = position.value.coerceIn(0f, (n - 1).toFloat())
                    val scrubX = pos * step
                    val scrubY = CurveMath.valueAt(scrubX, xs, ys, tangents)

                    // Rain probability: low bars on the base line, stronger with the chance.
                    for (i in 0 until n) {
                        val pop = hours[i].pop.coerceIn(0, 100)
                        if (pop <= 0) continue
                        val barHeight = max(barMax * pop / 100f, 2.dp.toPx())
                        val left = (xs[i] - barWidth / 2f).coerceIn(0f, size.width - barWidth)
                        drawRoundRect(
                            color = rainBar,
                            topLeft = Offset(left, plotBottom - barHeight),
                            size = Size(barWidth, barHeight),
                            cornerRadius = barCorner,
                            alpha = (0.35f + 0.5f * pop / 100f) * appear(xs[i]),
                        )
                    }

                    // Soft fill under the curve, revealed left to right.
                    clipRect(right = revealX) { drawPath(fill, fillBrush) }

                    // The temperature line. While the window is running, the hours already behind
                    // "jetzt" step back, so the eye starts where the day is.
                    val drawn = if (p >= 1f) {
                        line
                    } else {
                        segment.reset()
                        measure.getSegment(0f, lineLength * p, segment, true)
                        segment
                    }
                    if (nowX == null) {
                        drawPath(drawn, primary, style = lineStroke)
                    } else {
                        clipRect(right = nowX) { drawPath(drawn, primary, alpha = 0.4f, style = lineStroke) }
                        clipRect(left = nowX) { drawPath(drawn, primary, style = lineStroke) }
                    }

                    // The warmest hour, labelled above its marker.
                    val high = marks.first
                    appear(xs[high]).takeIf { it > 0f }?.let { a ->
                        val center = Offset(xs[high], ys[high])
                        drawCircle(cardColor, radius = markRadius, center = center, alpha = a)
                        drawCircle(primary, radius = markRadius, center = center, style = ringStroke, alpha = a)
                        drawText(
                            labels.high,
                            topLeft = Offset(
                                labelX(xs[high], labels.high.size.width.toFloat()),
                                ys[high] - markRadius - markGap - labels.high.size.height,
                            ),
                            alpha = a,
                        )
                    }
                    // The coldest hour, labelled below it; the label steps aside for the scrubber's line.
                    val low = marks.second
                    val lowLabel = labels.low
                    if (low != null && lowLabel != null) {
                        val a = appear(xs[low])
                        if (a > 0f) {
                            val center = Offset(xs[low], ys[low])
                            drawCircle(cardColor, radius = markRadius, center = center, alpha = a)
                            drawCircle(primary, radius = markRadius, center = center, style = ringStroke, alpha = a)
                            val clear = if (late > 0f) (abs(pos - low) * 2f).coerceIn(0f, 1f) else 1f
                            drawText(
                                lowLabel,
                                topLeft = Offset(
                                    labelX(xs[low], lowLabel.size.width.toFloat()),
                                    ys[low] + markRadius + markGap,
                                ),
                                alpha = a * clear,
                            )
                        }
                    }

                    // One emoji per stretch of the same weather, centred over it.
                    for (i in emojiShown) {
                        val emoji = labels.emojis[i]
                        drawText(
                            emoji,
                            topLeft = Offset(
                                labelX(emojiCenters[i], emoji.size.width.toFloat()),
                                (bands.emojiRow - emoji.size.height) / 2f,
                            ),
                            alpha = appear(emojiCenters[i]),
                        )
                    }

                    // The thumb of the scrubber on the axis: "jetzt" at rest in a running window,
                    // else the hour it points at.
                    val picked = scrub.picked
                    val thumbText = if (picked == null && nowIndex != null) labels.thumbNow else labels.thumbHours[picked ?: restIndex]
                    val thumb = Rect(Offset(labelX(scrubX, thumbSize.width), thumbTop), thumbSize)

                    // Hour axis (always visible); labels under the thumb step aside.
                    for (i in ticks) {
                        val label = labels.hours[i]
                        val topLeft = Offset(
                            labelX(xs[i], label.size.width.toFloat()),
                            bands.axisTop + (size.height - bands.axisTop - label.size.height) / 2f,
                        )
                        val bounds = Rect(topLeft, Size(label.size.width.toFloat(), label.size.height.toFloat()))
                        if (late > 0f && bounds.overlaps(thumb.inflate(3.dp.toPx()))) continue
                        drawText(label, topLeft = topLeft)
                    }

                    if (late > 0f) {
                        // Where "jetzt" is, while the scrubber is somewhere else.
                        if (nowX != null && nowY != null) {
                            val away = (abs(pos - (nowIndex ?: pos)) * 2f).coerceIn(0f, 1f) * late
                            if (away > 0f) {
                                drawCircle(cardColor, radius = 5.dp.toPx(), center = Offset(nowX, nowY), alpha = away)
                                drawCircle(primary, radius = 3.dp.toPx(), center = Offset(nowX, nowY), alpha = away)
                            }
                        }
                        drawLine(
                            color = primary.copy(alpha = 0.55f * late),
                            start = Offset(scrubX, scrubY),
                            end = Offset(scrubX, thumb.top),
                            strokeWidth = 1.5.dp.toPx(),
                        )
                        drawCircle(cardColor, radius = 7.5.dp.toPx(), center = Offset(scrubX, scrubY), alpha = late)
                        drawCircle(primary, radius = 5.dp.toPx(), center = Offset(scrubX, scrubY), alpha = late)
                        drawRoundRect(primary, topLeft = thumb.topLeft, size = thumb.size, cornerRadius = thumbCorner, alpha = late)
                        drawText(
                            thumbText,
                            topLeft = Offset(
                                thumb.left + (thumb.width - thumbText.size.width) / 2f,
                                thumb.top + (thumb.height - thumbText.size.height) / 2f,
                            ),
                            alpha = late,
                        )
                    }

                    if (focused) {
                        drawRoundRect(
                            color = primary,
                            topLeft = Offset(-focusOut, -focusOut),
                            size = Size(size.width + 2 * focusOut, size.height + 2 * focusOut),
                            cornerRadius = CornerRadius(12.dp.toPx()),
                            style = focusStroke,
                        )
                    }
                }
            },
    )
}

/**
 * What a screen reader hears of the chart before the picked hour: the window and its coldest and
 * warmest hour ("Temperaturverlauf in Leipzig von 10 bis 18 Uhr: 10 Uhr 13°, 15 Uhr 21°.").
 */
private fun chartDescription(day: DayWeather, hours: List<HourPoint>, marks: Pair<Int, Int?>, lang: AppLanguage): String {
    val strings = ComponentStrings.of(lang)
    val points = listOfNotNull(marks.second, marks.first).sorted().map { index ->
        val hour = hours[index]
        strings.chartPoint(hour.hour, Fmt.temp(hour.temp), null)
    }
    return strings.chartDescription(day.place.name, day.startHour, day.endHour, day.isTomorrow, points)
}

/**
 * Fractional index into [hours] for the current Berlin time, or null when the window is not
 * running right now (tomorrow's window, another day, before the start or after the end).
 */
private fun nowFraction(day: DayWeather, hours: List<HourPoint>, now: ZonedDateTime): Float? {
    if (day.isTomorrow) return null
    val date = runCatching { LocalDate.parse(day.date.trim()) }.getOrNull() ?: return null
    if (date != now.toLocalDate()) return null
    val index = hours.indexOfFirst { point ->
        val time = runCatching { LocalDateTime.parse(point.time.trim()) }.getOrNull()
        if (time != null) time.toLocalDate() == date && time.hour == now.hour else point.hour == now.hour
    }
    if (index < 0) return null
    val fraction = index + now.minute / 60f
    return if (fraction > hours.lastIndex) null else fraction
}

/** Current Berlin time, refreshed at every full minute while on screen. */
@Composable
private fun rememberBerlinMinute(): State<ZonedDateTime> =
    produceState(initialValue = ZonedDateTime.now(BERLIN)) {
        while (true) {
            val current = ZonedDateTime.now(BERLIN)
            value = current
            delay(((60 - current.second) * 1_000L).coerceAtLeast(1_000L))
        }
    }
