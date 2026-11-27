package com.cedrickgd.morgenbriefing.domain

import com.cedrickgd.morgenbriefing.data.model.CurrentConditions
import com.cedrickgd.morgenbriefing.data.model.DayOutlook
import com.cedrickgd.morgenbriefing.data.model.HourPoint
import com.cedrickgd.morgenbriefing.data.model.Place
import com.cedrickgd.morgenbriefing.data.model.WeatherSnapshot
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.max
import kotlin.math.min

/** One column of the hourly strip in the expanded weather card. */
data class HourColumn(
    val time: LocalDateTime,
    val temp: Double,
    val code: Int,
    val isDay: Boolean,
    /** Precipitation probability 0–100. */
    val pop: Int,
    /** The running hour: the strip's first, marked column. */
    val isNow: Boolean,
    /** Set on the first column of another day than the one before it: the day that begins here. */
    val newDay: LocalDate?,
) {
    val hour: Int get() = time.hour
    val condition: Condition get() = Condition.fromCode(code)
}

/** One row of the list of days; [barStart] and [barEnd] place its range on the list's common scale (0–1). */
data class DayRow(
    val date: LocalDate,
    val isToday: Boolean,
    val code: Int,
    val minTemp: Double,
    val maxTemp: Double,
    val maxPop: Int,
    val barStart: Float,
    val barEnd: Float,
)

/** The hours and days of one place, as the expanded weather card shows them. */
data class PlaceOutlook(val place: Place, val hourly: List<HourPoint>, val days: List<DayOutlook>)

/** What the expanded weather card shows beyond the current reading: hours, days, today's range. Pure. */
object WeatherOutlook {
    /** Columns in the hourly strip: a day from now on. */
    const val STRIP_HOURS = 24

    /** Rows in the list of days, today included. */
    const val DAYS_SHOWN = 6

    /** The strip's curve spans at least this many degrees, so a mild day reads as calm, not as a mountain. */
    const val MIN_CURVE_RANGE = 8.0

    /**
     * The places the card can show: home first, then the day place when it is somewhere else. A
     * snapshot stored before the hours from now on existed falls back to the day window's hours.
     */
    fun places(s: WeatherSnapshot): List<PlaceOutlook> {
        if (s.home.hourly.isEmpty()) return listOf(PlaceOutlook(s.day.place, s.day.hours, s.day.days))
        val home = PlaceOutlook(s.home.place, s.home.hourly, s.home.days)
        val elsewhere = s.day.place.lat != s.home.place.lat || s.day.place.lon != s.home.place.lon
        return if (elsewhere && s.day.hourly.isNotEmpty()) {
            listOf(home, PlaceOutlook(s.day.place, s.day.hourly, s.day.days))
        } else {
            listOf(home)
        }
    }

    /**
     * The strip's columns: the hours of [hourly] from the running hour of [now] on, at most [limit].
     * The running hour is marked and shows the [current] reading when that was taken in the same
     * hour, so the strip never contradicts the big temperature above it. A snapshot so old that
     * fewer than two of its hours are still ahead is shown whole, without a "now".
     */
    fun hourColumns(
        hourly: List<HourPoint>,
        current: CurrentConditions?,
        now: LocalDateTime,
        limit: Int = STRIP_HOURS,
    ): List<HourColumn> {
        val nowHour = now.truncatedTo(ChronoUnit.HOURS)
        val parsed = hourly.mapNotNull { point -> parse(point.time)?.let { it to point } }.sortedBy { it.first }
        val ahead = parsed.filter { !it.first.isBefore(nowHour) }
        val shown = (if (ahead.size >= 2) ahead else parsed).take(limit)
        val reading = current?.takeIf { parse(it.time)?.truncatedTo(ChronoUnit.HOURS) == nowHour }
        var day = now.toLocalDate()
        return shown.map { (time, point) ->
            val isNow = time == nowHour
            val newDay = time.toLocalDate().takeIf { it != day }
            day = time.toLocalDate()
            HourColumn(
                time = time,
                temp = if (isNow && reading != null) reading.temp else point.temp,
                code = if (isNow && reading != null) reading.code else point.code,
                isDay = if (isNow && reading != null) reading.isDay else point.isDay,
                pop = point.pop.coerceIn(0, 100),
                isNow = isNow,
                newDay = newDay,
            )
        }
    }

    /**
     * Where each temperature sits in the curve's band: 0 at its lower edge, 1 at the top. The band
     * spans the day's range, or [minRange] degrees around its middle when the day moves less, so a
     * flat day draws a calm line through the middle instead of a zigzag stretched to full height.
     */
    fun curveLevels(temps: List<Double>, minRange: Double = MIN_CURVE_RANGE): FloatArray {
        if (temps.isEmpty()) return FloatArray(0)
        val low = temps.min()
        val high = temps.max()
        val range = max(high - low, max(minRange, 0.1))
        val edge = (low + high) / 2.0 - range / 2.0
        return FloatArray(temps.size) { (((temps[it] - edge) / range).coerceIn(0.0, 1.0)).toFloat() }
    }

    /**
     * The rows of the list of days: [today] and the days after it, at most [count]. All bars share
     * one scale from the coldest minimum to the warmest maximum of the shown days.
     */
    fun dayRows(days: List<DayOutlook>, today: LocalDate, count: Int = DAYS_SHOWN): List<DayRow> {
        val shown = days
            .mapNotNull { day -> runCatching { LocalDate.parse(day.date.trim()) }.getOrNull()?.let { it to day } }
            .filter { !it.first.isBefore(today) }
            .sortedBy { it.first }
            .distinctBy { it.first }
            .take(count)
        if (shown.isEmpty()) return emptyList()
        val low = shown.minOf { min(it.second.minTemp, it.second.maxTemp) }
        val high = shown.maxOf { max(it.second.minTemp, it.second.maxTemp) }
        val span = max(high - low, 1.0)
        return shown.map { (date, day) ->
            val dayLow = min(day.minTemp, day.maxTemp)
            val dayHigh = max(day.minTemp, day.maxTemp)
            DayRow(
                date = date,
                isToday = date == today,
                code = day.code,
                minTemp = dayLow,
                maxTemp = dayHigh,
                maxPop = day.maxPop.coerceIn(0, 100),
                barStart = ((dayLow - low) / span).toFloat(),
                barEnd = ((dayHigh - low) / span).toFloat(),
            )
        }
    }

    /**
     * Today's lowest and highest temperature at home (min to max). From the day list where the
     * snapshot has one, else from the day window while that is today's; null when neither is.
     */
    fun todayRange(s: WeatherSnapshot, today: LocalDate): Pair<Double, Double>? {
        s.home.days.firstOrNull { it.date.trim() == today.toString() }?.let {
            return min(it.minTemp, it.maxTemp) to max(it.minTemp, it.maxTemp)
        }
        val window = s.day
        return if (!window.isTomorrow && window.date.trim() == today.toString()) window.minTemp to window.maxTemp else null
    }

    private fun parse(iso: String): LocalDateTime? = runCatching { LocalDateTime.parse(iso.trim()) }.getOrNull()
}
