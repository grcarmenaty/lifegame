package com.grcarmenaty.lifegame.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.grcarmenaty.lifegame.domain.bond.Bond
import com.grcarmenaty.lifegame.domain.bond.BondStage
import com.grcarmenaty.lifegame.ui.theme.DaemonAccent

/** Where the two of you stand, and what the next step takes. */
@Composable
fun BondLadder(bond: Bond, accent: DaemonAccent) {
    val stage = bond.stage
    val line = MaterialTheme.colorScheme.outlineVariant
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(
            Modifier.widthIn(max = 260.dp).fillMaxWidth().height(22.dp).clearAndSetSemantics {
                contentDescription = "Stage ${stage.ordinal + 1} of ${BondStage.entries.size}"
            }
        ) {
            val radius = 6.dp.toPx()
            val last = BondStage.entries.lastIndex
            fun at(i: Int) = Offset(radius * 1.6f + (size.width - radius * 3.2f) * i / last, size.height / 2)
            drawLine(line, at(0), at(last), strokeWidth = 2.dp.toPx())
            if (stage.ordinal > 0) drawLine(accent.color, at(0), at(stage.ordinal), strokeWidth = 3.dp.toPx())
            for (i in 0..last) {
                drawCircle(if (i <= stage.ordinal) accent.color else line, radius, at(i))
                if (i == stage.ordinal) drawCircle(accent.color, radius * 1.6f, at(i), style = Stroke(1.5.dp.toPx()))
            }
        }
        Text(stage.title, style = MaterialTheme.typography.titleMedium, color = accent.color)
        stage.next?.let { next ->
            Text(
                "${next.title}: ${bond.untilNext()}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(2.dp))
    }
}
