package com.cedrickgd.morgenbriefing.ui.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.ShortText
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.cedrickgd.morgenbriefing.data.model.AppSettings
import com.cedrickgd.morgenbriefing.data.model.NewsAge
import com.cedrickgd.morgenbriefing.data.model.PrefetchMode
import com.cedrickgd.morgenbriefing.data.model.WeatherCard
import com.cedrickgd.morgenbriefing.i18n.settingsStrings
import com.cedrickgd.morgenbriefing.ui.glass.GlassCard
import kotlin.math.roundToInt

/** Callbacks of the feed card. */
internal class FeedCardActions(
    val onSectionSize: (Int) -> Unit,
    val onNewsAge: (NewsAge) -> Unit,
    val onShowImages: (Boolean) -> Unit,
    val onReadInApp: (Boolean) -> Unit,
    val onReadableOnly: (Boolean) -> Unit,
    val onPrefetch: (PrefetchMode) -> Unit,
    val onHideRead: (Boolean) -> Unit,
    val onHideLong: (Boolean) -> Unit,
    /** Opens "Gelesen & ausgeblendet". */
    val onOpenHistory: () -> Unit,
)

/**
 * Settings section "Feed", one card of rows: in the feed – how many articles a topic shows in
 * "Für dich" (number and slider), how far back the feed reaches (value on the right, the options
 * open in place), pictures, hiding read stories and the way to the read and hidden ones
 * ([readCount], [hiddenCount]); while reading – the in-app reader, readable-only articles, long
 * articles and preloading. What a switch does opens from its info button.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun FeedCard(settings: AppSettings, actions: FeedCardActions, modifier: Modifier = Modifier, readCount: Int = 0, hiddenCount: Int = 0) {
    val strings = settingsStrings()
    val colors = MaterialTheme.colorScheme
    // Local while dragging; follows the stored value whenever it changes.
    var size by remember(settings.sectionSize) { mutableIntStateOf(settings.sectionSize) }
    val haptics = LocalHapticFeedback.current
    // The one choice whose options are open (they close each other): the card stays a list.
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    GlassCard(modifier = modifier.fillMaxWidth(), contentPadding = SettingsRowsPadding) {
        GroupLabel(strings.inTheFeed)
        Row(Modifier.heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(strings.perTopic, style = MaterialTheme.typography.titleMedium, color = colors.onSurface, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(12.dp))
            AnimatedContent(
                targetState = size,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "sectionSize",
            ) { value ->
                Text(text = value.toString(), style = MaterialTheme.typography.headlineSmall, color = colors.onSurface)
            }
        }
        Slider(
            value = size.toFloat(),
            onValueChange = {
                val next = it.roundToInt().coerceIn(AppSettings.MIN_SECTION_SIZE, AppSettings.MAX_SECTION_SIZE)
                if (next != size) haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                size = next
            },
            onValueChangeFinished = { actions.onSectionSize(size) },
            valueRange = AppSettings.MIN_SECTION_SIZE.toFloat()..AppSettings.MAX_SECTION_SIZE.toFloat(),
            steps = AppSettings.MAX_SECTION_SIZE - AppSettings.MIN_SECTION_SIZE - 1,
            thumb = { CalmSliderThumb() },
            track = { state -> CalmSliderTrack(state) },
            modifier = Modifier.semantics {
                contentDescription = strings.perTopicDescription
                stateDescription = size.toString()
            },
        )
        DisclosureRow(
            title = strings.newsAgeOverline,
            value = strings.newsAge(settings.newsAge),
            expanded = open == OPEN_AGE,
            onToggle = { open = if (open == OPEN_AGE) null else OPEN_AGE },
            leading = { IconTile(Icons.Rounded.DateRange, size = RowTileSize, tint = colors.secondary) },
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.selectableGroup(),
            ) {
                NewsAge.entries.forEach { age ->
                    ChoicePill(label = strings.newsAge(age), selected = age == settings.newsAge, onClick = { actions.onNewsAge(age) })
                }
            }
            Text(
                text = strings.newsAgeHint,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        ToggleRow(
            title = strings.showImages,
            detail = if (settings.showImages) strings.showImagesOn else strings.showImagesOff,
            checked = settings.showImages,
            onCheckedChange = actions.onShowImages,
            leading = { IconTile(Icons.Rounded.Image, size = RowTileSize) },
        )
        ToggleRow(
            title = strings.hideRead,
            detail = if (settings.hideRead) strings.hideReadOn else strings.hideReadOff,
            checked = settings.hideRead,
            onCheckedChange = actions.onHideRead,
            leading = { IconTile(Icons.Rounded.VisibilityOff, size = RowTileSize, tint = colors.tertiary) },
        )
        HistoryRow(
            title = strings.historyTitle,
            summary = strings.historySummary(readCount, hiddenCount),
            onClick = actions.onOpenHistory,
        )

        RowDivider(Modifier.padding(top = 6.dp))
        GroupLabel(strings.whileReading)
        ToggleRow(
            title = strings.readInApp,
            detail = if (settings.readInApp) strings.readInAppOn else strings.readInAppOff,
            checked = settings.readInApp,
            onCheckedChange = actions.onReadInApp,
            leading = { IconTile(Icons.AutoMirrored.Rounded.Article, size = RowTileSize) },
        )
        ToggleRow(
            title = strings.readableOnly,
            detail = if (settings.readableOnly) strings.readableOnlyOn else strings.readableOnlyOff,
            checked = settings.readableOnly,
            onCheckedChange = actions.onReadableOnly,
            leading = { IconTile(Icons.Rounded.VerifiedUser, size = RowTileSize, tint = StatusPalette.ok()) },
        )
        ToggleRow(
            title = strings.hideLong,
            detail = if (settings.hideLong) strings.hideLongOn else strings.hideLongOff,
            checked = settings.hideLong,
            onCheckedChange = actions.onHideLong,
            leading = { IconTile(Icons.AutoMirrored.Rounded.ShortText, size = RowTileSize, tint = colors.secondary) },
        )
        AnimatedVisibility(
            visible = settings.readInApp,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            DisclosureRow(
                title = strings.prefetch,
                value = strings.prefetchMode(settings.prefetch),
                expanded = open == OPEN_PREFETCH,
                onToggle = { open = if (open == OPEN_PREFETCH) null else OPEN_PREFETCH },
                leading = { IconTile(Icons.Rounded.CloudDownload, size = RowTileSize, tint = colors.tertiary) },
            ) {
                FlowRow(
                    modifier = Modifier.selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PrefetchMode.entries.forEach { mode ->
                        ChoicePill(label = strings.prefetchMode(mode), selected = mode == settings.prefetch, onClick = { actions.onPrefetch(mode) })
                    }
                }
                AnimatedContent(
                    targetState = settings.prefetch to settings.readableOnly,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "prefetchHint",
                ) { (mode, verified) ->
                    // "Nur vollständige Artikel" verifies (and so loads) ahead on any connection: say so.
                    Text(
                        text = if (verified) strings.prefetchWhileReadableOnly else strings.prefetchHint(mode),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }
    }
}

/** The accent label over a group of rows inside a card ("Im Feed", "Beim Lesen"). */
@Composable
internal fun GroupLabel(text: String, modifier: Modifier = Modifier) {
    Overline(text, color = MaterialTheme.colorScheme.primary, modifier = modifier.padding(top = 10.dp, bottom = 4.dp))
}

/** The row to "Gelesen & ausgeblendet": an icon tile, the title, how many stories it holds and a chevron. */
@Composable
private fun HistoryRow(title: String, summary: String, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(role = Role.Button, onClickLabel = title, onClick = onClick)
            .heightIn(min = SettingsRowHeight)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!crampedRows()) IconTile(Icons.Rounded.History, size = RowTileSize, tint = colors.secondary)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
            Text(summary, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = colors.onSurfaceVariant)
    }
}

/**
 * Settings "Orte & Zeitfenster", last card: which blocks the weather card on "Heute" shows
 * besides "Vor der Tür". What a block is opens from its info button.
 */
@Composable
internal fun WeatherCardsCard(settings: AppSettings, onToggle: (WeatherCard, Boolean) -> Unit, modifier: Modifier = Modifier) {
    val strings = settingsStrings()
    val colors = MaterialTheme.colorScheme
    GlassCard(modifier = modifier.fillMaxWidth(), contentPadding = SettingsRowsPadding) {
        GroupLabel(strings.weatherCardsOverline)
        Text(
            text = strings.weatherCardsHint,
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 2.dp),
        )
        WeatherCard.entries.forEach { card ->
            ToggleRow(
                title = strings.weatherCardTitle(card),
                detail = strings.weatherCardText(card),
                checked = card in settings.weatherCards,
                onCheckedChange = { onToggle(card, it) },
                leading = {
                    when (card) {
                        WeatherCard.WARNINGS -> IconTile(Icons.Rounded.WarningAmber, size = RowTileSize, tint = StatusPalette.attention())
                        WeatherCard.CURVE -> IconTile(Icons.AutoMirrored.Rounded.ShowChart, size = RowTileSize)
                        WeatherCard.CLOTHING -> IconTile(Icons.Rounded.Checkroom, size = RowTileSize, tint = colors.tertiary)
                    }
                },
            )
        }
    }
}

private const val OPEN_AGE = "age"
private const val OPEN_PREFETCH = "prefetch"

/**
 * A selectable pill for one of a few options (segmented choice on a glass card), optionally with
 * an icon; [description] replaces the label for screen readers when the icon means something.
 */
@Composable
internal fun ChoicePill(label: String, selected: Boolean, onClick: () -> Unit, icon: ImageVector? = null, description: String? = null) {
    val colors = MaterialTheme.colorScheme
    val content = if (selected) colors.onPrimary else colors.onSurface
    Row(
        modifier = Modifier
            .heightIn(min = 44.dp)
            .clip(CircleShape)
            .then(if (selected) Modifier.background(colors.primary) else Modifier.lamina(CircleShape, strong = true))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .then(if (description != null) Modifier.semantics(mergeDescendants = true) { contentDescription = description } else Modifier)
            .padding(start = if (icon != null) 12.dp else 16.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text = label, style = MaterialTheme.typography.labelLarge, color = content, maxLines = 1)
    }
}
