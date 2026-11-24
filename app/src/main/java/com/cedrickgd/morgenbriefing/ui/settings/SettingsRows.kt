package com.cedrickgd.morgenbriefing.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cedrickgd.morgenbriefing.i18n.settingsStrings
import com.cedrickgd.morgenbriefing.i18n.sourcesStrings
import com.cedrickgd.morgenbriefing.ui.glass.SkyTextInset

/*
 * The compact rows of the settings (docs/DESIGN.md §7 "Einstellungen"): the title of a category
 * page, cards made of rows with hairlines between them, a row that shows its value on the right
 * and opens its choices in place, the info button, and the row of a category on the settings page.
 */

/** Inner padding of a settings card: its text stands 16 dp from the glass, like every card (§5). */
internal val SettingsCardPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)

/** Padding of a card that is only a list of rows: the rows bring their own height. */
internal val SettingsRowsPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)

/** Space between two cards of one section (§5). */
internal val SettingsCardGap = 12.dp

/** Smallest height of a settings row: a touch target with a little air. */
internal val SettingsRowHeight = 52.dp

/** The leading icon tile of a compact row. */
internal val RowTileSize = 32.dp

/** The icon tile of a category on the settings page. */
internal val CategoryTileSize = 36.dp

/**
 * Whether the rows of this screen are short of width: a narrow phone, a large font, or both.
 * Rows then drop their icon tile and put a value under its name instead of beside it, so no
 * word of a name is broken in the middle.
 */
@Composable
internal fun crampedRows(): Boolean =
    SettingsLayout.cramped(LocalConfiguration.current.screenWidthDp, LocalDensity.current.fontScale)

/** Layout rules of the settings rows that need no Compose. */
internal object SettingsLayout {
    /** Width in dp per unit of font scale below which a row is cramped. */
    const val ROOMY_WIDTH = 330f

    /** True when [widthDp] at [fontScale] leaves a row's name too little room beside tile, value and switch. */
    fun cramped(widthDp: Int, fontScale: Float): Boolean = widthDp / fontScale.coerceAtLeast(0.5f) < ROOMY_WIDTH
}

/** The name of a category at the top of its page: one serif line on the cards' text line. */
@Composable
internal fun SettingsHeading(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title,
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .padding(start = SkyTextInset, end = SkyTextInset, top = 4.dp, bottom = 4.dp)
            .semantics { heading() },
    )
}

/** The hairline between two rows of a card; [inset] moves its start to the rows' text. */
@Composable
internal fun RowDivider(modifier: Modifier = Modifier, inset: Dp = 0.dp) {
    HorizontalDivider(
        modifier = modifier.padding(start = inset),
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
    )
}

/**
 * A setting with a few options: the name on the left, the current [value] in accent on the
 * right and a chevron. A tap opens [content] (the options, a line about them) right under the
 * row and closes it again; screen readers hear the name, the value and whether it is open.
 */
@Composable
internal fun DisclosureRow(
    title: String,
    value: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val strings = sourcesStrings()
    val cramped = crampedRows()
    val rotation by animateFloatAsState(if (expanded) 180f else 0f, label = "disclosureChevron")
    Column(modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable(role = Role.Button, onClick = onToggle)
                .semantics { stateDescription = if (expanded) strings.expanded else strings.collapsed }
                .heightIn(min = SettingsRowHeight)
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leading != null && !cramped) {
                leading()
                Spacer(Modifier.width(12.dp))
            }
            if (cramped) {
                // No room beside the name: the value moves under it.
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                    Text(value, style = MaterialTheme.typography.labelLarge, color = colors.primary)
                }
            } else {
                Text(title, style = MaterialTheme.typography.titleMedium, color = colors.onSurface, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(12.dp))
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.primary,
                    textAlign = TextAlign.End,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 132.dp),
                )
            }
            Icon(
                imageVector = Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier
                    .padding(start = 4.dp)
                    .size(22.dp)
                    .graphicsLayer { rotationZ = rotation },
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(Modifier.padding(top = 2.dp, bottom = 10.dp), content = content)
        }
    }
}

/**
 * The small "i" beside a setting named [about]: opens and closes the explanation under it
 * ([InfoText]). 48 dp to touch; in accent while the explanation is open.
 */
@Composable
internal fun InfoButton(about: String, open: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val label = settingsStrings().infoAbout(about)
    val sources = sourcesStrings()
    IconButton(
        onClick = onToggle,
        modifier = modifier.semantics { stateDescription = if (open) sources.expanded else sources.collapsed },
    ) {
        Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = label,
            tint = if (open) colors.primary else colors.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

/** The explanation an [InfoButton] opens: a quiet paragraph that screen readers hear when it appears. */
@Composable
internal fun InfoText(text: String, visible: Boolean, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(top = 2.dp, bottom = 10.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

/** Where the text of a [CategoryRow] starts: card edge, tile and gap. Hairlines start here too. */
internal val CategoryTextInset = 16.dp + CategoryTileSize + 12.dp

/**
 * One category on the settings page: its symbol on a tile in the category's colour, its name,
 * one line with the current values and a chevron. The whole row opens the category's page.
 * [attention] puts a small amber mark before the chevron: something on that page failed (the
 * page names it).
 */
@Composable
internal fun CategoryRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    summary: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    attention: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 60.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(icon, size = CategoryTileSize, tint = tint)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
            Text(summary, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        if (attention) {
            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = StatusPalette.attention(), modifier = Modifier.size(18.dp))
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = colors.onSurfaceVariant)
    }
}
