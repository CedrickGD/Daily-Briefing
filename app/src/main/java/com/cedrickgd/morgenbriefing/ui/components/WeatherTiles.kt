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
import kotlin.math.roundToInt

/** Below this visibility the "Sicht" tile takes the place of the UV index. */
private const val LOW_VISIBILITY_M = 5_000.0

internal enum class DetailKind { FEELS, RAIN, SNOW, WIND, HUMIDITY, UV, VISIBILITY, SUNRISE, SUNSET }

/** One tile of the detail grid: what is measured ([label]) and the reading ([value]). */
internal data class DetailTile(val kind: DetailKind, val label: String, val value: String)

/**
 * The readings at home right now, in the order of the grid: felt temperature, rain (or snow) in
 * the next hours, wind, humidity, the day's UV index (the visibility instead while it is low) and
 * the next turn of the sun. Pure.
 */
internal fun detailTiles(snapshot: WeatherSnapshot, lang: AppLanguage): List<DetailTile> = buildList {
    val strings = ComponentStrings.of(lang)
    val home = snapshot.home
    val current = home.current
    add(DetailTile(DetailKind.FEELS, strings.feelsLabel, Fmt.temp(current.feels)))

    // "Schnee" on a snowy morning, "Schneeregen" when both fall: the word follows the weather codes.
    val kind = precipKind(home)
    val pop = (home.nextHours.maxOfOrNull { it.pop } ?: 0).coerceIn(0, 100)
    val falls = if (kind == PrecipKind.RAIN) DetailKind.RAIN else DetailKind.SNOW
    add(DetailTile(falls, kind.word(lang), Fmt.percent(pop, lang).keepUnits()))

    add(DetailTile(DetailKind.WIND, strings.windLabel, strings.kmh(current.windKmh.roundToInt()).keepUnits()))
    if (current.humidity > 0) {
        add(DetailTile(DetailKind.HUMIDITY, strings.humidityLabel, Fmt.percent(current.humidity.coerceIn(0, 100), lang).keepUnits()))
    }

    val visibility = current.visibilityM
    val today = current.time.trim().take(10)
    val uv = home.days.firstOrNull { it.date.trim() == today }?.uvMax
        ?: snapshot.day.uvMax.takeIf { !snapshot.day.isTomorrow }
    if (visibility != null && visibility < LOW_VISIBILITY_M) {
        add(DetailTile(DetailKind.VISIBILITY, strings.visibilityLabel, strings.km(Fmt.decimal(visibility / 1000.0, 1, lang)).keepUnits()))
    } else if (uv != null) {
        add(DetailTile(DetailKind.UV, strings.uvLabel, uv.roundToInt().coerceAtLeast(0).toString()))
    }

    sunTile(home, strings)?.let(::add)
}

/**
 * The next turn of the sun: today's sunrise while it is still dark before it, the sunset during
 * the day, and after sunset tomorrow's sunrise, never a sunset that is hours past.
 */
internal fun sunTile(home: HomeWeather, strings: ComponentStrings): DetailTile? {
    val now = localTimeOf(home.current.time)
    val sunrise = parseClock(home.sunrise)
    val sunset = parseClock(home.sunset)
    return when {
        now != null && sunrise != null && now.isBefore(sunrise) ->
            DetailTile(DetailKind.SUNRISE, strings.sunriseLabel, home.sunrise.trim())
        now != null && sunset != null && !now.isBefore(sunset) && home.sunriseTomorrow.isNotBlank() ->
            DetailTile(DetailKind.SUNRISE, strings.sunriseLabel, home.sunriseTomorrow.trim())
        home.sunset.isNotBlank() -> DetailTile(DetailKind.SUNSET, strings.sunsetLabel, home.sunset.trim())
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

/**
 * The readings at home as a grid of quiet tiles, two to a row and all the same size: an icon and
 * what it measures, the value below. An odd last tile takes the whole row. Each tile is one item
 * for a screen reader ("Wind, 13 km/h").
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
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .clearAndSetSemantics { contentDescription = "${tile.label}, ${tile.value}" },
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
        Text(
            text = tile.value,
            style = typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
