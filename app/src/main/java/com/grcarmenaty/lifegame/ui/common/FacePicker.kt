package com.grcarmenaty.lifegame.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.grcarmenaty.lifegame.domain.DaemonFaceCatalog
import com.grcarmenaty.lifegame.domain.LifeTheme
import com.grcarmenaty.lifegame.domain.VoicePreset
import com.grcarmenaty.lifegame.ui.theme.accent

/**
 * Choosing a face: twelve distinct ones laid out in full, and every
 * other face behind "More faces" in a panel that scrolls on its own.
 *
 * [selectedRes] is the highlighted drawable; [onSelect] reports both the
 * stable face name (for persistence) and the resId.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FacePicker(
    preset: VoicePreset,
    theme: LifeTheme?,
    selectedRes: Int,
    onSelect: (faceName: String, res: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var all by rememberSaveable { mutableStateOf(false) }
    // Fixed while choosing, so faces don't move under the finger.
    val short = remember(preset, theme) { DaemonFaceCatalog.shortlist(preset, theme, selectedRes) }
    val pick = { res: Int -> onSelect(DaemonFaceCatalog.nameForRes(res) ?: "", res) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (!all) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().selectableGroup(),
            ) {
                short.forEachIndexed { i, res -> FaceCell(res, i, preset, res == selectedRes) { pick(res) } }
            }
        } else {
            val faces = remember(preset, theme) { DaemonFaceCatalog.orderedFor(preset, theme) }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 76.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().selectableGroup().heightIn(max = 420.dp),
            ) {
                itemsIndexed(faces, key = { _, res -> res }) { i, res ->
                    FaceCell(res, i, preset, res == selectedRes) { pick(res) }
                }
            }
        }
        TextButton(onClick = { all = !all }) { Text(if (all) "Fewer faces" else "More faces") }
    }
}

@Composable
private fun FaceCell(res: Int, index: Int, preset: VoicePreset, isSelected: Boolean, onPick: () -> Unit) {
    val shape = MaterialTheme.shapes.medium
    Box(
        modifier = Modifier
            .size(76.dp)
            .clip(shape)
            .background(
                if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
            )
            .border(
                if (isSelected) 2.dp else 1.dp,
                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape,
            )
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onPick)
            .semantics { contentDescription = faceLabel(DaemonFaceCatalog.nameForRes(res), index) },
        contentAlignment = Alignment.Center,
    ) {
        DaemonPortrait(
            face = res,
            voice = preset,
            size = 56.dp,
            tint = if (isSelected) preset.accent.color else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** "face_drill_sergeant_sleep_2" → "Face 5: drill sergeant sleep 2". */
private fun faceLabel(name: String?, index: Int): String {
    val words = name?.removePrefix("face_")?.replace('_', ' ')
    return if (words.isNullOrBlank()) "Face ${index + 1}" else "Face ${index + 1}: $words"
}
