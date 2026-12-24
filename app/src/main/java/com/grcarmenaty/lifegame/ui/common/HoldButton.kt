package com.grcarmenaty.lifegame.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.grcarmenaty.lifegame.ui.theme.DaemonAccent
import kotlinx.coroutines.launch

private const val HOLD_MILLIS = 1100

/**
 * A button that asks to be held: for the two moments that should feel
 * deliberate, closing a pact and claiming a boon. Letting go early costs
 * nothing and says what to do.
 *
 * Screen readers and keyboards activate it with a plain click, since
 * holding means something else there.
 */
@Composable
fun HoldButton(
    label: String,
    accent: DaemonAccent,
    onHeld: () -> Unit,
    modifier: Modifier = Modifier,
    /** Follows the hold, 0 to 1, for a scene that fills along with it. */
    onProgress: (Float) -> Unit = {},
) {
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val held by rememberUpdatedState(onHeld)
    var letGoEarly by remember { mutableStateOf(false) }
    var spent by remember { mutableStateOf(false) }

    val report by rememberUpdatedState(onProgress)
    LaunchedEffect(Unit) { snapshotFlow { progress.value }.collect { report(it) } }

    fun finish() {
        if (spent) return
        spent = true
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        held()
    }

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .clip(MaterialTheme.shapes.large)
                .background(accent.color)
                .drawWithContent {
                    drawRect(
                        accent.onColor.copy(alpha = 0.32f),
                        size = Size(size.width * progress.value, size.height),
                    )
                    drawContent()
                }
                .semantics(mergeDescendants = true) {
                    role = Role.Button
                    onClick(label = null) { finish(); true }
                }
                .onKeyEvent {
                    val go = it.type == KeyEventType.KeyUp &&
                        (it.key == Key.Enter || it.key == Key.DirectionCenter || it.key == Key.Spacebar)
                    if (go) finish()
                    go
                }
                .focusable()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown()
                        letGoEarly = false
                        val filling = scope.launch {
                            progress.animateTo(1f, tween(HOLD_MILLIS, easing = LinearEasing))
                        }
                        // Timed here, not by the animation: with animations
                        // turned off that one ends at once, and brushing the
                        // button would close a pact.
                        val released = withTimeoutOrNull(HOLD_MILLIS.toLong()) {
                            waitForUpOrCancellation()
                            true
                        }
                        if (released == null) finish()
                        else {
                            filling.cancel()
                            letGoEarly = true
                            scope.launch { progress.animateTo(0f, tween(180)) }
                        }
                    }
                }
                .padding(horizontal = 20.dp, vertical = 14.dp),
        ) {
            Text(
                label,
                style = MaterialTheme.typography.titleMedium,
                color = accent.onColor,
                textAlign = TextAlign.Center,
            )
        }
        Text(
            if (letGoEarly) "Keep holding until it fills." else "",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}
