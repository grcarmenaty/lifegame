package com.grcarmenaty.lifegame.ui.daily

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.grcarmenaty.lifegame.data.entities.BoonClaim
import com.grcarmenaty.lifegame.data.entities.MinorQuest
import com.grcarmenaty.lifegame.domain.DaemonFaceSuggestions
import com.grcarmenaty.lifegame.domain.bond.BondStage
import com.grcarmenaty.lifegame.domain.dialogue.VoiceBook
import com.grcarmenaty.lifegame.domain.dialogue.VoiceBook.Slot
import com.grcarmenaty.lifegame.ui.common.ActionCard
import com.grcarmenaty.lifegame.ui.common.DaemonPortrait
import com.grcarmenaty.lifegame.ui.common.HoldButton
import com.grcarmenaty.lifegame.ui.common.spoken
import com.grcarmenaty.lifegame.ui.theme.DaemonAccent
import com.grcarmenaty.lifegame.ui.theme.SpeechStyle
import com.grcarmenaty.lifegame.ui.theme.accent
import kotlinx.coroutines.launch

/**
 * A daemon's day: what it says, what it asks, and every way to answer.
 * Shared by Today and by the daemon's own page.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DaemonDay(
    block: DaemonDailyBlock,
    viewModel: DailyViewModel,
    onAudience: (Long) -> Unit,
    onAgreeOnPact: () -> Unit,
    modifier: Modifier = Modifier,
    centered: Boolean = false,
) {
    val accent = block.voice.accent
    val haptics = LocalHapticFeedback.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Speech(block.speech, centered)

        block.claimedToday.forEach { text ->
            Text(
                "Yours today: $text",
                style = MaterialTheme.typography.titleSmall,
                color = accent.color,
            )
        }

        // One matter at a time: the bond first, then a pact, a boon, doubts.
        val stage = block.newStage
        val ripe = block.pacts.firstOrNull { it.isRipe }.takeIf { stage == null }
        val claim = block.askAbout.takeIf { stage == null && ripe == null }
        val doubt = block.inDoubt.takeIf { stage == null && ripe == null && claim == null }
        if (stage != null) StageCard(stage, block, onAcknowledge = { viewModel.celebrate(block) })
        if (ripe != null) AudienceCard(ripe, block, onAudience)
        if (claim != null) {
            QuestionCard(
                question = VoiceBook.say(block.voice, Slot.BOON_ASK, claim.id, "boon" to claim.text),
                accent = accent,
                answers = listOf(
                    "Lovely" to { viewModel.answerClaim(claim, BoonClaim.GOOD, block) },
                    "Not yet" to { viewModel.answerClaim(claim, BoonClaim.NOT_YET, block) },
                    "Not quite" to { viewModel.answerClaim(claim, BoonClaim.MEH, block) },
                ),
            )
        }
        doubt?.let { item ->
            val small = item.minor.smallerTitle
            QuestionCard(
                question = VoiceBook.say(block.voice, Slot.STILL_BELONGS, item.minor.id, "act" to item.minor.title),
                accent = accent,
                answers = listOfNotNull(
                    "It stays" to { viewModel.keep(item) },
                    small?.let { "Only “$it”" to { viewModel.keepAsSmaller(item, it) } },
                    "Let it go" to { viewModel.letGo(item) },
                ),
            )
        }

        if (block.wishes > 0) {
            OutlinedButton(
                onClick = { viewModel.openRitual(block) },
                border = BorderStroke(1.dp, accent.color),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = accent.color),
            ) {
                Text(if (block.wishes == 1) "1 wish to claim" else "${block.wishes} wishes to claim")
            }
        }

        when (block.status) {
            DayStatus.NO_QUESTS -> Button(
                onClick = onAgreeOnPact,
                colors = ButtonDefaults.buttonColors(accent.color, accent.onColor),
            ) { Text("Agree on a pact") }
            DayStatus.PAUSED -> block.pausedPacts.forEach { pact ->
                OutlinedButton(onClick = { viewModel.callBack(pact.id, block) }) {
                    Text("Call back “${pact.title}”")
                }
            }
            else -> Unit
        }

        block.pacts.filter { it.asks.isNotEmpty() }.forEach { pact ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PactTitle(pact)
                pact.asks.forEach { item ->
                    key(item.minor.id) {
                        ActRow(
                            item = item,
                            accent = accent,
                            canNegotiate = true,
                            onToggle = {
                                if (item.isOpen) {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.complete(item.minor.id)
                                } else viewModel.undo(item.minor.id, block.daemon.id)
                            },
                            onSmaller = { viewModel.smaller(item, block) },
                            onFull = { viewModel.backToFull(item, block) },
                            onDecline = { viewModel.decline(item, block) },
                            onUndoDecline = { viewModel.undoDecline(item, block) },
                        )
                    }
                }
            }
        }

        val more = block.pacts.filter { it.more.isNotEmpty() }
        if (more.isNotEmpty()) {
            var open by rememberSaveable(block.daemon.id) { mutableStateOf(false) }
            TextButton(onClick = { open = !open }) {
                Text(
                    if (open) "That's enough for today" else "I can do more",
                    color = accent.color,
                )
            }
            AnimatedVisibility(open) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    more.forEach { pact ->
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            PactTitle(pact, showDays = false)
                            pact.more.forEach { item ->
                                key(item.minor.id) {
                                    ActRow(item, accent, canNegotiate = false, onToggle = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        viewModel.complete(item.minor.id)
                                    })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PactTitle(pact: PactGroup, showDays: Boolean = true) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = pact.major.title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        if (showDays) Text(
            text = ripeness(pact),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

internal fun ripeness(pact: PactGroup): String =
    if (pact.isRipe) "ripe" else "${pact.company} of ${pact.major.ripenDays} days"

/** The two of you grew closer. Seen once, and it comes with a wish. */
@Composable
private fun StageCard(stage: BondStage, block: DaemonDailyBlock, onAcknowledge: () -> Unit) {
    val accent = block.voice.accent
    val slot = when (stage) {
        BondStage.STRANGER, BondStage.ACQUAINTANCE -> Slot.STAGE_ACQUAINTANCE
        BondStage.CONFIDANT -> Slot.STAGE_CONFIDANT
        BondStage.COMPANION -> Slot.STAGE_COMPANION
        BondStage.KIN -> Slot.STAGE_KIN
    }
    Surface(
        shape = MaterialTheme.shapes.large,
        color = accent.color,
        contentColor = accent.onColor,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(spoken(VoiceBook.say(block.voice, slot, block.daemon.id)), style = SpeechStyle)
            Text(
                "You and ${block.daemon.name} are ${stage.together} now.",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(stage.brings, style = MaterialTheme.typography.bodyLarge)
            Button(
                onClick = onAcknowledge,
                colors = ButtonDefaults.buttonColors(accent.onColor, accent.color),
            ) { Text("Take the wish it brings") }
        }
    }
}

/** The daemon asks to be seen: the way into closing a ripe pact. */
@Composable
private fun AudienceCard(pact: PactGroup, block: DaemonDailyBlock, onAudience: (Long) -> Unit) {
    val accent = block.voice.accent
    Surface(
        shape = MaterialTheme.shapes.large,
        color = accent.color,
        contentColor = accent.onColor,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp)) {
            Text(
                spoken(VoiceBook.say(block.voice, Slot.PACT_READY, pact.major.id, "pact" to pact.major.title)),
                style = SpeechStyle,
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { onAudience(pact.major.id) },
                colors = ButtonDefaults.buttonColors(accent.onColor, accent.color),
            ) { Text("Give ${block.daemon.name} an audience") }
        }
    }
}

/** A question from the daemon with a few ready answers. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QuestionCard(
    question: String,
    accent: DaemonAccent,
    answers: List<Pair<String, () -> Unit>>,
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp)) {
            Text(spoken(question), style = SpeechStyle)
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                answers.forEach { (label, onAnswer) ->
                    OutlinedButton(
                        onClick = onAnswer,
                        border = BorderStroke(1.dp, accent.color),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = accent.color),
                    ) { Text(label) }
                }
            }
        }
    }
}

/**
 * One act. The row is a checkbox: tapping an open one completes it,
 * tapping a finished one takes it back. Under an ask sit the two other
 * honest answers.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActRow(
    item: ActItem,
    accent: DaemonAccent,
    canNegotiate: Boolean,
    onToggle: () -> Unit,
    onSmaller: () -> Unit = {},
    onFull: () -> Unit = {},
    onDecline: () -> Unit = {},
    onUndoDecline: () -> Unit = {},
) {
    val done = !item.isOpen && !item.isDeclined
    val settled = done || item.isDeclined
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (item.isDeclined) Color.Transparent else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (settled) MaterialTheme.colorScheme.outlineVariant else MaterialTheme.colorScheme.outline,
        ),
        modifier = Modifier.fillMaxWidth().animateContentSize(),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .then(
                        if (item.isDeclined) Modifier
                        else Modifier
                            .toggleable(value = done, role = Role.Checkbox, onValueChange = { onToggle() })
                            .semantics { stateDescription = if (done) "Done. Tap to undo" else "Not done" }
                    )
                    .heightIn(min = if (canNegotiate && !settled) 48.dp else 56.dp)
                    .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = if (canNegotiate && !settled) 0.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CheckSeal(done, if (item.isDeclined) MaterialTheme.colorScheme.outlineVariant else accent.color, accent)
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (settled) MaterialTheme.colorScheme.onSurfaceVariant
                                else MaterialTheme.colorScheme.onSurface,
                        textDecoration = if (done) TextDecoration.LineThrough else null,
                    )
                    Text(
                        text = actDetail(item),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (item.isDeclined) {
                    TextButton(onClick = onUndoDecline) { Text("Undo") }
                }
            }
            if (canNegotiate && !settled) {
                FlowRow(modifier = Modifier.padding(start = 44.dp, end = 8.dp)) {
                    if (item.isSmall) TextButton(onClick = onFull) { Text("Back to full") }
                    else TextButton(onClick = onSmaller) { Text("Smaller") }
                    TextButton(onClick = onDecline) { Text("Not today") }
                }
            }
        }
    }
}

private fun actDetail(item: ActItem): String {
    val m = item.minor
    if (item.isDeclined) return "Not today"
    if (item.isSmall) return "The small version. It counts in full."
    if (m.cadence == MinorQuest.CADENCE_ONE_OFF) return "Once"
    val cadence = MinorQuest.cadenceLongLabel(m.cadence, m.cadenceCount, m.parsedCadenceDays())
    val total = m.effectiveCount()
    // The stored counter belongs to the window it was made in, so it is
    // only shown when today's acts prove it current.
    return if (total > 1 && item.doneToday > 0) "$cadence · ${m.completionsThisWindow} of $total" else cadence
}

/** What the daemon says. Fades between lines so a reply feels like one. */
@Composable
internal fun Speech(text: String?, centered: Boolean = false) {
    AnimatedContent(
        targetState = text,
        transitionSpec = {
            (fadeIn(tween(320, delayMillis = 90)) + slideInVertically(tween(320, delayMillis = 90)) { it / 5 })
                .togetherWith(fadeOut(tween(120)))
        },
        label = "speech",
        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 54.dp),
    ) { line ->
        if (!line.isNullOrEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                line.split("\n").forEach {
                    Text(
                        spoken(it),
                        style = SpeechStyle,
                        textAlign = if (centered) TextAlign.Center else TextAlign.Start,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        } else {
            Spacer(Modifier.height(54.dp))
        }
    }
}

/** The seal pressed on a finished act: it lands, then the tick is drawn. */
@Composable
private fun CheckSeal(done: Boolean, ring: Color, accent: DaemonAccent) {
    val press by animateFloatAsState(
        if (done) 1f else 0f,
        spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow),
        label = "press",
    )
    val tick by animateFloatAsState(if (done) 1f else 0f, tween(260, delayMillis = if (done) 120 else 0), label = "tick")
    Canvas(Modifier.size(28.dp)) {
        val stroke = 2.dp.toPx()
        val radius = size.minDimension / 2
        drawCircle(ring, radius = radius - stroke / 2, style = Stroke(stroke))
        if (press > 0f) drawCircle(accent.color, radius = radius * press)
        if (tick > 0f) {
            val a = Offset(size.width * 0.29f, size.height * 0.52f)
            val b = Offset(size.width * 0.44f, size.height * 0.67f)
            val c = Offset(size.width * 0.72f, size.height * 0.36f)
            val path = Path().apply {
                moveTo(a.x, a.y)
                val first = (tick / 0.4f).coerceAtMost(1f)
                lineTo(a.x + (b.x - a.x) * first, a.y + (b.y - a.y) * first)
                if (tick > 0.4f) {
                    val second = (tick - 0.4f) / 0.6f
                    lineTo(b.x + (c.x - b.x) * second, b.y + (c.y - b.y) * second)
                }
            }
            drawPath(path, accent.onColor, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

// ---- Dialogs that belong to a daemon's day ----

/** Hosts what [DaemonDay] can open. Place once per screen. */
@Composable
fun DayDialogs(viewModel: DailyViewModel, blocks: List<DaemonDailyBlock>) {
    val shrinking by viewModel.shrinking.collectAsStateWithLifecycle()
    val ritual by viewModel.ritual.collectAsStateWithLifecycle()

    shrinking?.let { item ->
        val block = blocks.firstOrNull { b -> b.pacts.any { p -> p.asks.any { it.minor.id == item.minor.id } } }
        if (block != null) ShrinkDialog(
            item = item,
            onDismiss = viewModel::cancelShrink,
            onConfirm = { viewModel.shrink(item, it, block) },
        )
    }
    ritual?.let { r ->
        blocks.firstOrNull { it.daemon.id == r.daemonId }?.let { BoonSheet(r, it, viewModel) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShrinkDialog(item: ActItem, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by rememberSaveable(item.minor.id) { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("What's the smallest version that still counts?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Of “${item.minor.title}”. You only write it once; it will be here next time.")
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(80) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("The small version") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (text.isNotBlank()) onConfirm(text) }),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Just five minutes of it", "Only the first step", "Half of it").forEach { idea ->
                        SuggestionChip(onClick = { text = idea }, label = { Text(idea) })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text) }, enabled = text.isNotBlank()) { Text("Do this today") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Choose a boon, hold to claim it, hear the daemon grant it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BoonSheet(ritual: BoonRitual, block: DaemonDailyBlock, viewModel: DailyViewModel) {
    val accent = block.voice.accent
    ModalBottomSheet(
        onDismissRequest = viewModel::closeRitual,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            DaemonPortrait(DaemonFaceSuggestions.faceForDaemon(block.daemon), block.voice, size = 112.dp)
            val chosen = ritual.chosen
            when {
                ritual.words != null -> {
                    Text(spoken(ritual.words), style = SpeechStyle, textAlign = TextAlign.Center)
                    Button(
                        onClick = viewModel::closeRitual,
                        colors = ButtonDefaults.buttonColors(accent.color, accent.onColor),
                    ) { Text("Thank you") }
                }
                chosen == null -> {
                    Text(
                        "Which one will it be?",
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.semantics { heading() },
                    )
                    block.boons.filter { it.count > 0 }.forEach { boon ->
                        ActionCard(onClick = { viewModel.chooseBoon(boon) }) {
                            Text(boon.text, style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (boon.count == 1) "1 wish" else "${boon.count} wishes",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                else -> {
                    Text(
                        chosen.text,
                        style = MaterialTheme.typography.headlineMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        "For today. ${block.daemon.name} will ask how it was.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    HoldButton("Hold to claim it", accent, onHeld = { viewModel.claim(chosen, block.voice) })
                }
            }
        }
    }
}

/** Shows notices with their undo. Place once per screen. */
@Composable
fun NoticeEffect(viewModel: DailyViewModel, snackbar: SnackbarHostState) {
    LaunchedEffect(viewModel) {
        viewModel.notices.collect { notice ->
            // A new one replaces the last, never queues.
            snackbar.currentSnackbarData?.dismiss()
            launch {
                val result = snackbar.showSnackbar(
                    message = notice.message,
                    actionLabel = notice.undo?.let { "Undo" },
                    duration = SnackbarDuration.Long,
                )
                if (result == SnackbarResult.ActionPerformed) viewModel.undoNotice(notice)
            }
        }
    }
}
