package com.grcarmenaty.lifegame.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.grcarmenaty.lifegame.domain.LifeTheme

/**
 * Theme chooser that mirrors [VoicePresetPicker]'s card format: each
 * [LifeTheme] is a selectable card (title + helper), with a trailing
 * "Other" card for free-text. Selecting "Other" reports `null`; the
 * caller surfaces the free-text archetype field only in that case.
 */
@Composable
fun ThemePicker(
    selectedKey: String,
    onPick: (LifeTheme?) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LifeTheme.entries.forEach { theme ->
            val isSel = theme.key.equals(selectedKey, ignoreCase = true)
            // Always clickable so a tap re-picks and advances the ritual.
            ThemeCard(
                title = theme.display,
                helper = theme.helper,
                isSelected = isSel,
                onClick = { onPick(theme) },
            )
        }
        val otherSel = selectedKey.equals("OTHER", ignoreCase = true)
        ThemeCard(
            title = "Other",
            helper = "Write your own — the daemon uses its base voice.",
            isSelected = otherSel,
            onClick = { onPick(null) },
        )
    }
}

@Composable
private fun ThemeCard(
    title: String,
    helper: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    ChoiceCard(isSelected = isSelected, onClick = onClick) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(
            helper,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
