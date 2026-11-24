package com.cedrickgd.morgenbriefing.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.cedrickgd.morgenbriefing.domain.ClothingAdvice
import com.cedrickgd.morgenbriefing.i18n.ComponentStrings
import com.cedrickgd.morgenbriefing.i18n.LocalAppLanguage
import com.cedrickgd.morgenbriefing.ui.theme.OverlineLetterSpacing

/**
 * "ANZIEHEN": the advised pieces as quiet chips (🧥 Jacke, ☂️ Schirm …) and one line of advice –
 * the clothing part of the expanded weather card on "Heute" (the card is the caller's). The chips
 * are the ones "Vor der Tür" uses, in the accent's tint, so the card keeps one chip shape.
 */
@Composable
fun ClothingSection(advice: ClothingAdvice, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val language = LocalAppLanguage.current
    Column(modifier.fillMaxWidth()) {
        Text(
            text = ComponentStrings.of(language).clothingTitle.uppercase(language.locale),
            style = typography.labelMedium.copy(letterSpacing = OverlineLetterSpacing),
            color = colors.onSurfaceVariant,
            modifier = Modifier.semantics { heading() },
        )
        if (advice.items.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (item in advice.items) {
                    Pill(text = item.label, emoji = item.emoji, container = colors.primary.copy(alpha = 0.12f))
                }
            }
        }
        if (advice.text.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Text(text = advice.text, style = typography.bodyMedium, color = colors.onSurface)
        }
    }
}
