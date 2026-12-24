package com.grcarmenaty.lifegame.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.grcarmenaty.lifegame.domain.DaemonFaceSuggestions
import com.grcarmenaty.lifegame.domain.VoicePreset
import com.grcarmenaty.lifegame.ui.theme.SpeechStyle
import com.grcarmenaty.lifegame.ui.theme.accent

@Composable
fun VoicePresetPicker(
    selected: VoicePreset,
    onSelect: (VoicePreset) -> Unit,
    modifier: Modifier = Modifier,
    collapsible: Boolean = false,
) {
    // When collapsible, default to collapsed (only the chosen preset visible).
    // When not collapsible (summoning ritual), always show every preset.
    var expanded by rememberSaveable { mutableStateOf(!collapsible) }

    Column(
        modifier = modifier.selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (!expanded) {
            // Collapsed: only the chosen preset is rendered, in its highlighted
            // form. The toggle below brings the full list back.
            PresetCard(preset = selected, isSelected = true, onClick = null)
        } else {
            // Expanded: every preset in its natural enum order, with the
            // current selection highlighted IN PLACE. Earlier the picker
            // re-pinned the selected card to the top, which read as the
            // list jumping back to the start each time you picked from
            // further down. Keep order stable; let the highlight move.
            VoicePreset.entries.forEach { preset ->
                val isSel = preset == selected
                PresetCard(
                    preset = preset,
                    isSelected = isSel,
                    // Always clickable — even the already-selected card —
                    // so a tap can drive navigation (the summoning ritual
                    // advances on pick, including re-picking the default).
                    onClick = {
                        onSelect(preset)
                        if (collapsible) expanded = false
                    },
                )
            }
        }

        if (collapsible) {
            Spacer(Modifier.height(2.dp))
            TextButton(
                onClick = { expanded = !expanded },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (expanded) "Show only selected" else "Show all voices")
            }
        }
    }
}

@Composable
private fun PresetCard(
    preset: VoicePreset,
    isSelected: Boolean,
    onClick: (() -> Unit)?,
) {
    ChoiceCard(
        isSelected = isSelected,
        onClick = onClick,
        leading = {
            DaemonPortrait(
                face = DaemonFaceSuggestions.faceFor(preset),
                voice = preset,
                size = 52.dp,
            )
        },
    ) {
        Text(
            preset.displayName,
            style = MaterialTheme.typography.titleMedium,
            color = preset.accent.color,
        )
        Text("“${preset.sample}”", style = SpeechStyle.copy(fontSize = 18.sp, lineHeight = 22.sp))
    }
}
