package com.cedrickgd.morgenbriefing.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.cedrickgd.morgenbriefing.domain.ClothingAdvice
import com.cedrickgd.morgenbriefing.i18n.ComponentStrings
import com.cedrickgd.morgenbriefing.i18n.LocalAppLanguage

/**
 * "Anziehen" in the expanded weather card: the advised pieces as quiet chips in the accent's tint
 * (🧥 Jacke, ☂️ Schirm …), in one row that wraps only when it must. The chips say what they are
 * and the reasons are in the numbers above them, so there is neither a title nor a sentence. One
 * item for a screen reader: "Anziehen: Jacke, Schirm".
 */
@Composable
fun ClothingRow(advice: ClothingAdvice, modifier: Modifier = Modifier) {
    if (advice.items.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    val language = LocalAppLanguage.current
    val title = ComponentStrings.of(language).clothingTitle
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = "$title: " + advice.items.joinToString(", ") { it.label } },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (item in advice.items) {
            Pill(text = item.label, emoji = item.emoji, container = colors.primary.copy(alpha = 0.12f))
        }
    }
}
