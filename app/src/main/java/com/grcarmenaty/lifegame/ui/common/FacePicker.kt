package com.grcarmenaty.lifegame.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.grcarmenaty.lifegame.domain.DaemonFaceCatalog
import com.grcarmenaty.lifegame.domain.LifeTheme
import com.grcarmenaty.lifegame.domain.VoicePreset
import com.grcarmenaty.lifegame.ui.theme.accent

/**
 * Expanded, scrollable panel of daemon faces. The three faces for the
 * daemon's own (archetype, theme) lead, followed by the archetype's
 * other faces, then every remaining face — see
 * [DaemonFaceCatalog.orderedFor]. A bounded-height [LazyVerticalGrid]
 * shows a panel of options at once and scrolls internally; only visible
 * cells compose, so the full ~630-face set stays cheap. Its fixed max
 * height lets it nest safely inside the verticalScroll screens that
 * host it.
 *
 * [selectedRes] is the currently-highlighted drawable; [onSelect]
 * reports both the stable face name (for persistence) and the resId.
 */
@Composable
fun FacePicker(
    preset: VoicePreset,
    theme: LifeTheme?,
    selectedRes: Int,
    onSelect: (faceName: String, res: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val faces = DaemonFaceCatalog.orderedFor(preset, theme)
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 72.dp),
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup()
            .heightIn(min = 180.dp, max = 280.dp),
        contentPadding = PaddingValues(4.dp),
    ) {
        itemsIndexed(faces, key = { _, res -> res }) { index, res ->
            val isSelected = res == selectedRes
            val border = if (isSelected)
                MaterialTheme.colorScheme.primary
            else
                MaterialTheme.colorScheme.outlineVariant
            val container = if (isSelected)
                MaterialTheme.colorScheme.primaryContainer
            else
                MaterialTheme.colorScheme.surface
            val tint = if (isSelected)
                preset.accent.color
            else
                MaterialTheme.colorScheme.onSurfaceVariant
            Box(
                modifier = Modifier
                    .padding(4.dp)
                    .size(64.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(container)
                    .border(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = border,
                        shape = RoundedCornerShape(12.dp),
                    )
                    .selectable(selected = isSelected, role = Role.RadioButton) {
                        onSelect(DaemonFaceCatalog.nameForRes(res) ?: "", res)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(res),
                    contentDescription = faceLabel(DaemonFaceCatalog.nameForRes(res), index),
                    tint = tint,
                    modifier = Modifier.size(44.dp),
                )
            }
        }
    }
}

/** "face_drill_sergeant_sleep_2" → "Face 5: drill sergeant sleep 2". */
private fun faceLabel(name: String?, index: Int): String {
    val words = name?.removePrefix("face_")?.replace('_', ' ')
    return if (words.isNullOrBlank()) "Face ${index + 1}" else "Face ${index + 1}: $words"
}
