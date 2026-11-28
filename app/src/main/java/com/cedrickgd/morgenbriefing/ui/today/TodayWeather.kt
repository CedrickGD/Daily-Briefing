package com.cedrickgd.morgenbriefing.ui.today

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cedrickgd.morgenbriefing.data.model.DayWeather
import com.cedrickgd.morgenbriefing.data.model.WeatherCard
import com.cedrickgd.morgenbriefing.domain.Condition
import com.cedrickgd.morgenbriefing.domain.Fmt
import com.cedrickgd.morgenbriefing.domain.PlaceOutlook
import com.cedrickgd.morgenbriefing.domain.WeatherOutlook
import com.cedrickgd.morgenbriefing.domain.condition
import com.cedrickgd.morgenbriefing.domain.precipKind
import com.cedrickgd.morgenbriefing.i18n.AppLanguage
import com.cedrickgd.morgenbriefing.i18n.FeedStrings
import com.cedrickgd.morgenbriefing.i18n.LocalAppLanguage
import com.cedrickgd.morgenbriefing.i18n.WeatherStrings
import com.cedrickgd.morgenbriefing.i18n.feedStrings
import com.cedrickgd.morgenbriefing.ui.brief.WeatherUi
import com.cedrickgd.morgenbriefing.ui.components.ClothingRow
import com.cedrickgd.morgenbriefing.ui.components.CountUpTemperature
import com.cedrickgd.morgenbriefing.ui.components.DayList
import com.cedrickgd.morgenbriefing.ui.components.FloatingSymbol
import com.cedrickgd.morgenbriefing.ui.components.HourStrip
import com.cedrickgd.morgenbriefing.ui.components.WeatherDetailTiles
import com.cedrickgd.morgenbriefing.ui.components.entrance
import com.cedrickgd.morgenbriefing.ui.components.heroDescription
import com.cedrickgd.morgenbriefing.ui.components.motionDisabled
import com.cedrickgd.morgenbriefing.ui.components.rememberBerlinMinute
import com.cedrickgd.morgenbriefing.ui.components.rememberEntrance
import com.cedrickgd.morgenbriefing.ui.glass.GlassLevel
import com.cedrickgd.morgenbriefing.ui.glass.glass
import com.cedrickgd.morgenbriefing.ui.news.CardInset
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/** From this rain probability on (in the day window) the summary names the rain instead of "trocken". */
internal const val RAIN_NOTE_FROM = 30

/** "Berlin · sonnig": the home place and the condition there now. Pure. */
internal fun weatherPlaceLine(weather: WeatherUi, lang: AppLanguage): String {
    val home = weather.snapshot.home
    val condition = Condition.fromCode(home.current.code)
    return listOf(home.place.name.trim(), condition.labelFor(home.current.isDay, lang))
        .filter { it.isNotBlank() }
        .joinToString(" · ")
}

/**
 * The one line under the place on the collapsed weather card: "5° – 10° · trocken · Jacke" – the
 * day window's range, its rain ("Regen 60 %", "Schnee 40 %" or "trocken") and the first piece of
 * the clothing advice, which only shows while "Anziehen" is switched on ([cards]). Pure.
 */
internal fun weatherSummaryLine(weather: WeatherUi, cards: Set<WeatherCard>, lang: AppLanguage): String {
    val day = weather.snapshot.day
    return buildList {
        if (day.hours.isNotEmpty()) add("${Fmt.temp(day.minTemp)} – ${Fmt.temp(day.maxTemp)}")
        add(rainNote(day, lang))
        if (WeatherCard.CLOTHING in cards) {
            weather.clothing?.items?.firstOrNull()?.label?.trim()?.takeIf { it.isNotEmpty() }?.let(::add)
        }
    }.joinToString(" · ")
}

/** "Regen 60 %" (or snow, sleet) from [RAIN_NOTE_FROM] % in the day window, else "trocken". */
internal fun rainNote(day: DayWeather, lang: AppLanguage): String {
    val pop = day.maxPop.coerceIn(0, 100)
    if (pop < RAIN_NOTE_FROM) return FeedStrings.of(lang).dry
    val kind = precipKind(day.hours.map { it.condition })
    return "${kind.word(lang)} ${Fmt.percent(pop, lang)}"
}

/**
 * The line under the place while the card is open: "↑ 3° ↓ -1° · gefühlt -6°", today's highest and
 * lowest temperature at home and what it feels like now. Without a range for today (an old
 * snapshot whose window is tomorrow's) only the felt temperature. Pure.
 */
internal fun weatherHeroLine(weather: WeatherUi, today: LocalDate, lang: AppLanguage): String {
    val snapshot = weather.snapshot
    val range = WeatherOutlook.todayRange(snapshot, today)
    return listOfNotNull(
        range?.let { (low, high) -> "↑ ${Fmt.temp(high)}  ↓ ${Fmt.temp(low)}" },
        WeatherStrings.of(lang).feelsLike(Fmt.temp(snapshot.home.current.feels)),
    ).joinToString(" · ")
}

/**
 * The weather of "Heute" as one glass card (docs/DESIGN.md §7). Collapsed: the condition, the big
 * serif temperature, "Ort · Zustand" and one line "min – max · Regen/trocken · Kleidungstipp", and
 * a chevron. A tap opens it: the header grows into the hero (bigger temperature, "↑ max ↓ min ·
 * gefühlt"), and below it follow the day's headline, the hours from now on as a strip to slide,
 * the days ahead, the readings as tiles and what to wear, each as the weather blocks in the
 * settings allow ([cards]). Warnings are not part of it: they stay visible below the card.
 *
 * Everything in the card stands on one edge, [CardInset] from the glass on both sides. Only the
 * hourly strip runs from glass to glass, since it scrolls; its first column starts on that edge.
 *
 * @param expanded remembered across launches by the caller.
 * @param onCustomize opens the switches for the card's blocks in the settings.
 */
@Composable
internal fun WeatherSummaryCard(
    weather: WeatherUi,
    cards: Set<WeatherCard>,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onCustomize: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snapshot = weather.snapshot
    val current = snapshot.home.current
    val condition = Condition.fromCode(current.code)
    val language = LocalAppLanguage.current
    val strings = feedStrings()
    val colors = MaterialTheme.colorScheme
    val still = motionDisabled()
    val now by rememberBerlinMinute()
    val today = now.toLocalDate()
    val place = remember(weather, language) { weatherPlaceLine(weather, language) }
    val summary = remember(weather, cards, language) { weatherSummaryLine(weather, cards, language) }
    val heroLine = remember(weather, today, language) { weatherHeroLine(weather, today, language) }
    val description = remember(weather, summary, language) {
        heroDescription(snapshot.home, condition, language) + ". " + summary
    }
    val settle = if (still) snap<Float>() else spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
    val chevron by animateFloatAsState(if (expanded) 180f else 0f, settle, label = "weatherChevron")
    // Open, the header is the card's hero: the temperature and its emoji take a step up in size.
    val hero by animateFloatAsState(if (expanded) 1f else 0f, settle, label = "weatherHero")

    Column(
        modifier
            .fillMaxWidth()
            .glass(shape = WeatherCardShape, level = GlassLevel.Regular)
            .then(if (still) Modifier else Modifier.animateContentSize(spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow))),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .clickable(
                    indication = ripple(),
                    interactionSource = null,
                    role = Role.Button,
                    onClickLabel = if (expanded) strings.weatherCollapse else strings.weatherExpand,
                    onClick = { onExpandedChange(!expanded) },
                )
                .clearAndSetSemantics {
                    contentDescription = description
                    stateDescription = if (expanded) strings.weatherExpandedState else strings.weatherCollapsedState
                }
                .padding(start = CardInset, end = 12.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FloatingSymbol(condition, current.isDay, size = (40f + 10f * hero).dp)
            Spacer(Modifier.width(12.dp))
            CountUpTemperature(
                target = current.temp,
                style = TextStyle(
                    fontFamily = FontFamily.Serif,
                    fontSize = (36f + 12f * hero).sp,
                    lineHeight = (40f + 14f * hero).sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.5).sp,
                ),
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = place,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.onSurface,
                    // Narrow or with a large font the condition takes a second line instead of being cut off.
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val line = if (expanded) heroLine else summary
                if (line.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        // One line; large font sizes may take a second one instead of losing the tip.
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier
                    .size(24.dp)
                    .graphicsLayer { rotationZ = chevron },
            )
        }
        if (expanded) {
            ExpandedWeather(weather, cards, now.toLocalDateTime().truncatedTo(ChronoUnit.HOURS), onCustomize)
        }
    }
}

/** Between two sections of the open card, and between a hairline and what it separates. */
private val SectionGap = 16.dp

/** The day in one serif sentence, right under the hero. */
private val HeadlineStyle = TextStyle(
    fontFamily = FontFamily.Serif,
    fontWeight = FontWeight.SemiBold,
    fontSize = 18.sp,
    lineHeight = 24.sp,
)

/**
 * What the card adds when open; fades in each time. Top to bottom, [SectionGap] apart and all on
 * the card's edge: the day's headline (it closes the hero), a hairline, the hourly strip, a
 * hairline, the days ahead, the detail tiles, what to wear, and last the way to the switches that
 * show or hide the blocks. [hour] is the running hour.
 */
@Composable
private fun ExpandedWeather(
    weather: WeatherUi,
    cards: Set<WeatherCard>,
    hour: LocalDateTime,
    onCustomize: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val snapshot = weather.snapshot
    val entrance = rememberEntrance(durationMillis = 360)
    val edge = Modifier.padding(horizontal = CardInset)
    val places = remember(snapshot) { WeatherOutlook.places(snapshot) }
    var picked by rememberSaveable { mutableIntStateOf(0) }
    val outlook = places[picked.coerceIn(0, places.lastIndex)]

    Column(modifier.fillMaxWidth().entrance(entrance, distance = 8.dp)) {
        if (weather.headline.isNotBlank()) {
            Text(
                text = weather.headline,
                style = HeadlineStyle,
                color = colors.onSurface,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = edge.padding(top = 2.dp),
            )
            Spacer(Modifier.height(SectionGap))
        }
        if (WeatherCard.CURVE in cards) {
            val hours = remember(outlook, snapshot, hour) {
                val reading = snapshot.home.current.takeIf { outlook === places.first() }
                WeatherOutlook.hourColumns(outlook.hourly, reading, hour)
            }
            val days = remember(outlook, hour) { WeatherOutlook.dayRows(outlook.days, hour.toLocalDate()) }
            Hairline(edge)
            if (places.size > 1) {
                PlaceSwitch(places, picked, onPick = { picked = it }, modifier = edge.padding(top = 4.dp))
            }
            if (hours.size >= 2) {
                HourStrip(hours, edge = CardInset, modifier = Modifier.padding(vertical = if (places.size > 1) 4.dp else 6.dp))
            }
            if (days.size >= 2) {
                Hairline(edge)
                DayList(
                    days,
                    edge.padding(vertical = 8.dp),
                    now = snapshot.home.current.temp.takeIf { outlook === places.first() },
                )
            } else {
                Spacer(Modifier.height(SectionGap - 6.dp))
            }
        } else {
            Hairline(edge)
            Spacer(Modifier.height(SectionGap))
        }
        WeatherDetailTiles(snapshot, edge)
        if (WeatherCard.CLOTHING in cards) {
            weather.clothing?.takeIf { it.items.isNotEmpty() }?.let { advice ->
                Spacer(Modifier.height(SectionGap))
                ClothingRow(advice, edge)
            }
        }
        Spacer(Modifier.height(4.dp))
        CustomizeLink(onCustomize, edge)
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun Hairline(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)),
    )
}

/**
 * Which place the hours and days are for, when the day is spent somewhere else than at home: the
 * two names as tabs, the chosen one in the text colour over a soft fill.
 */
@Composable
private fun PlaceSwitch(places: List<PlaceOutlook>, picked: Int, onPick: (Int) -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(modifier.selectableGroup(), verticalAlignment = Alignment.CenterVertically) {
        places.forEachIndexed { index, outlook ->
            val selected = index == picked
            Box(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .weight(1f, fill = false)
                    .clip(RoundedCornerShape(14.dp))
                    .selectable(selected = selected, role = Role.Tab, onClick = { onPick(index) }),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = outlook.place.name,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) colors.onSurface else colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(colors.onSurface.copy(alpha = if (selected) 0.08f else 0f))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
            if (index < places.lastIndex) Spacer(Modifier.width(4.dp))
        }
    }
}

/** "Blöcke ein- und ausblenden": a quiet way to the switches for the hours and the clothing in the settings. */
@Composable
private fun CustomizeLink(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Tune, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(text = feedStrings().weatherCustomize, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
    }
}

private val WeatherCardShape = RoundedCornerShape(26.dp)
