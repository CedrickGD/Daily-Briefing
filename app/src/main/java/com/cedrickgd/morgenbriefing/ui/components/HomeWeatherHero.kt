package com.cedrickgd.morgenbriefing.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cedrickgd.morgenbriefing.data.model.CurrentConditions
import com.cedrickgd.morgenbriefing.data.model.HomeWeather
import com.cedrickgd.morgenbriefing.domain.Condition
import com.cedrickgd.morgenbriefing.domain.Fmt
import com.cedrickgd.morgenbriefing.i18n.AppLanguage
import com.cedrickgd.morgenbriefing.i18n.ComponentStrings
import com.cedrickgd.morgenbriefing.ui.glass.decorativeMotion
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.OffsetDateTime

/** Temperature that counts up from 0° on first appearance and glides to new values on refresh. */
@Composable
internal fun CountUpTemperature(target: Double, style: TextStyle, modifier: Modifier = Modifier) {
    val skip = motionDisabled()
    var played by rememberSaveable { mutableStateOf(false) }
    val value = remember { Animatable(if (played || skip) target.toFloat() else 0f) }
    LaunchedEffect(target, skip) {
        if (skip) {
            value.snapTo(target.toFloat())
        } else {
            value.animateTo(
                target.toFloat(),
                tween(durationMillis = if (played) 600 else 1_100, easing = FastOutSlowInEasing),
            )
        }
        played = true
    }
    Text(
        text = Fmt.temp(value.value.toDouble()),
        style = style,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        modifier = modifier,
    )
}

/** The condition emoji, bobbing gently (static with reduced motion and with light effects). */
@Composable
internal fun FloatingEmoji(emoji: String, modifier: Modifier = Modifier, size: TextUnit = 56.sp) {
    val skip = motionDisabled() || !decorativeMotion()
    val bob = if (skip) {
        null
    } else {
        rememberInfiniteTransition(label = "emoji").animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(3_200, easing = LinearEasing), RepeatMode.Reverse),
            label = "emojiBob",
        )
    }
    Emoji(
        emoji = emoji,
        size = size,
        modifier = modifier
            .graphicsLayer {
                val b = bob?.value ?: 0f
                // Smooth ease in/out of the linear ping-pong value.
                val eased = b * (1.5f - 0.5f * b * b)
                translationY = eased * 3.dp.toPx()
                rotationZ = eased * 2f
            },
    )
}

/** The drawn weather symbol, bobbing gently like [FloatingEmoji] (static with reduced motion and light effects). */
@Composable
internal fun FloatingSymbol(condition: Condition, isDay: Boolean, size: Dp, modifier: Modifier = Modifier) {
    val skip = motionDisabled() || !decorativeMotion()
    val bob = if (skip) {
        null
    } else {
        rememberInfiniteTransition(label = "symbol").animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(3_200, easing = LinearEasing), RepeatMode.Reverse),
            label = "symbolBob",
        )
    }
    WeatherSymbol(
        condition = condition,
        isDay = isDay,
        size = size,
        modifier = modifier.graphicsLayer {
            val b = bob?.value ?: 0f
            val eased = b * (1.5f - 0.5f * b * b)
            translationY = eased * 2.dp.toPx()
        },
    )
}

/** A number never wraps away from its unit ("80 %", "12 km/h"). */
internal fun String.keepUnits(): String = replace(" %", " %").replace(" km", " km")

/** "Vor der Tür in Berlin: 10°, gefühlt 8°, sonnig" for TalkBack. */
internal fun heroDescription(home: HomeWeather, condition: Condition, lang: AppLanguage): String {
    val current: CurrentConditions = home.current
    return ComponentStrings.of(lang).outsideDescription(
        place = home.place.name,
        temp = Fmt.temp(current.temp),
        feels = Fmt.temp(current.feels),
        condition = condition.labelFor(current.isDay, lang),
    )
}

/** Local time of an ISO timestamp with or without offset; null when unparsable. */
internal fun localTimeOf(iso: String): LocalTime? =
    runCatching { LocalDateTime.parse(iso.trim()).toLocalTime() }.getOrNull()
        ?: runCatching { OffsetDateTime.parse(iso.trim()).toLocalTime() }.getOrNull()

/** `HH:mm` (or ISO date-time) → time; null when unparsable. */
internal fun parseClock(value: String): LocalTime? =
    runCatching { LocalTime.parse(value.trim()) }.getOrNull() ?: localTimeOf(value)
