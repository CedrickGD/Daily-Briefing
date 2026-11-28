package com.cedrickgd.morgenbriefing.ui.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.cedrickgd.morgenbriefing.data.BERLIN
import com.cedrickgd.morgenbriefing.data.model.AppSettings
import com.cedrickgd.morgenbriefing.i18n.LocalAppLanguage
import com.cedrickgd.morgenbriefing.i18n.commonStrings
import com.cedrickgd.morgenbriefing.i18n.settingsStrings
import com.cedrickgd.morgenbriefing.ui.glass.GlassCard
import kotlinx.coroutines.delay
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/**
 * Settings section 2 "Morgenbriefing": the time huge in serif (tap → time picker), the on/off
 * switch, the countdown to the next briefing and the test notification.
 */
@Composable
internal fun BriefingCard(
    settings: AppSettings,
    now: ZonedDateTime,
    reduceMotion: Boolean,
    onToggle: (Boolean) -> Unit,
    onEditTime: () -> Unit,
    onTest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = settingsStrings()
    val lang = LocalAppLanguage.current
    val enabled = settings.notificationsEnabled
    val time = clockLabel(settings.notifyHour, settings.notifyMinute)
    val countdown = remember(now, settings.notifyHour, settings.notifyMinute, lang) {
        nextBriefingCountdown(now, nextBriefingAt(now, settings.notifyHour, settings.notifyMinute), lang)
    }
    val common = commonStrings()
    val haptic = rememberToggleHaptics()
    val timeAlpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.42f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "timeAlpha",
    )

    // The time stays the largest thing on the page; a narrow phone or a large font gets one size less.
    val roomy = LocalConfiguration.current.screenWidthDp >= 360 && LocalDensity.current.fontScale <= 1.15f
    val timeStyle = if (roomy) MaterialTheme.typography.displayMedium else MaterialTheme.typography.displaySmall

    GlassCard(modifier = modifier.fillMaxWidth(), contentPadding = SettingsCardPadding) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(onClickLabel = strings.changeTime, role = Role.Button, onClick = onEditTime)
                    .semantics(mergeDescendants = true) {
                        contentDescription = strings.timeDescription(time)
                        stateDescription = if (enabled) common.on else common.off
                    }
                    .padding(end = 8.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                AnimatedContent(
                    targetState = time,
                    transitionSpec = {
                        if (reduceMotion) {
                            fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        } else {
                            (slideInVertically(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)) { it / 2 } + fadeIn()) togetherWith
                                (slideOutVertically { -it / 2 } + fadeOut())
                        }
                    },
                    label = "briefingTime",
                ) { label ->
                    Text(
                        text = label,
                        style = timeStyle,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .graphicsLayer { alpha = timeAlpha }
                            .clearAndSetSemantics { },
                    )
                }
                if (strings.clockSuffix.isNotEmpty()) {
                    Text(
                        text = strings.clockSuffix,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .padding(start = 6.dp, bottom = 8.dp)
                            .clearAndSetSemantics { },
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(start = 8.dp, bottom = 11.dp)
                        .size(18.dp),
                )
            }
            // No second weighted child here: two of them would split the row and cut "Uhr" short.
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .toggleable(
                        value = enabled,
                        role = Role.Switch,
                        onValueChange = { value ->
                            haptic(value)
                            onToggle(value)
                        },
                    )
                    .semantics { contentDescription = strings.briefingSwitch }
                    .padding(6.dp),
            ) {
                GlassSwitch(checked = enabled)
            }
        }
        Text(
            text = if (enabled) countdown else strings.briefingIsOff,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        GlassPillButton(
            text = strings.testNotification,
            onClick = onTest,
            icon = Icons.Rounded.NotificationsActive,
            style = PillStyle.Tonal,
        )
    }
}

/** Berlin time that ticks once per minute (for countdowns), without per-frame work. */
@Composable
internal fun rememberMinuteClock(): ZonedDateTime {
    var now by remember { mutableStateOf(ZonedDateTime.now(BERLIN)) }
    LaunchedEffect(Unit) {
        while (true) {
            val current = ZonedDateTime.now(BERLIN)
            now = current
            val nextMinute = current.truncatedTo(ChronoUnit.MINUTES).plusMinutes(1)
            delay(ChronoUnit.MILLIS.between(current, nextMinute).coerceAtLeast(250))
        }
    }
    return now
}
