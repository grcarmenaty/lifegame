package com.grcarmenaty.lifegame.ui.audience

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.grcarmenaty.lifegame.data.entities.MajorQuest
import com.grcarmenaty.lifegame.data.entities.MinorQuest
import com.grcarmenaty.lifegame.domain.DaemonFaceSuggestions
import com.grcarmenaty.lifegame.domain.LocalDay
import com.grcarmenaty.lifegame.domain.PantheonRepository
import com.grcarmenaty.lifegame.domain.catalog.QuestCatalog
import com.grcarmenaty.lifegame.domain.dialogue.VoiceBook
import com.grcarmenaty.lifegame.domain.dialogue.VoiceBook.Slot
import com.grcarmenaty.lifegame.ui.common.ActionCard
import com.grcarmenaty.lifegame.ui.common.ChoiceCard
import com.grcarmenaty.lifegame.ui.common.DaemonPortrait
import com.grcarmenaty.lifegame.ui.common.DurationPicker
import com.grcarmenaty.lifegame.ui.common.HoldButton
import com.grcarmenaty.lifegame.ui.common.spoken
import com.grcarmenaty.lifegame.ui.summoning.CheckRow
import com.grcarmenaty.lifegame.ui.summoning.CustomMinorAdder
import com.grcarmenaty.lifegame.ui.summoning.MajorPickStep
import com.grcarmenaty.lifegame.ui.summoning.MinorPickStep
import com.grcarmenaty.lifegame.ui.summoning.SelMajor
import com.grcarmenaty.lifegame.ui.summoning.SelMinor
import com.grcarmenaty.lifegame.ui.summoning.SummonSelection
import com.grcarmenaty.lifegame.ui.summoning.SummonSelectionSaver
import com.grcarmenaty.lifegame.ui.summoning.toMajorSpecs
import com.grcarmenaty.lifegame.ui.theme.DaemonAccent
import com.grcarmenaty.lifegame.ui.theme.SpeechStyle
import com.grcarmenaty.lifegame.ui.theme.accent
import com.grcarmenaty.lifegame.ui.theme.pantheonTopBarColors
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

/** The climax: a daemon asks to be seen, and a pact is closed. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudienceScreen(repository: PantheonRepository, majorId: Long, onDone: () -> Unit) {
    val viewModel: AudienceViewModel = viewModel(factory = AudienceViewModel.factory(repository, majorId))
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.over) { if (state.over) onDone() }

    val editing = state.scene == Scene.DEEPEN || state.scene == Scene.NEW
    BackHandler(enabled = editing) { viewModel.goTo(Scene.WHAT_NOW) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {},
                colors = pantheonTopBarColors(),
                navigationIcon = {
                    IconButton(onClick = { if (editing) viewModel.goTo(Scene.WHAT_NOW) else onDone() }) {
                        if (editing) Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        else Icon(Icons.Default.Close, contentDescription = "Back to Today")
                    }
                },
            )
        },
    ) { padding ->
        val daemon = state.daemon ?: return@Scaffold
        // The ring round the face closes as the user holds, and stays closed.
        var held by remember { mutableFloatStateOf(0f) }
        AnimatedContent(
            targetState = state.scene,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "scene",
            modifier = Modifier.fillMaxSize().padding(padding).imePadding(),
        ) { scene ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                val small = scene == Scene.DEEPEN || scene == Scene.NEW
                PactRing(
                    amount = if (scene == Scene.ARRIVAL) held else 1f,
                    closed = scene != Scene.ARRIVAL,
                    color = state.voice.accent.color,
                    size = if (small) 112.dp else 216.dp,
                ) {
                    DaemonPortrait(
                        face = DaemonFaceSuggestions.faceForDaemon(daemon),
                        voice = state.voice,
                        size = if (small) 76.dp else 148.dp,
                    )
                }
                when (scene) {
                    Scene.ARRIVAL -> Arrival(state, onHeld = viewModel::close, onLater = onDone, onProgress = { held = it })
                    Scene.CLOSED -> Closed(state, viewModel)
                    Scene.WHAT_NOW -> WhatNow(state, viewModel)
                    Scene.DEEPEN -> Deepen(state, onAgree = viewModel::deepen)
                    Scene.NEW -> Begin(state, onAgree = viewModel::begin)
                    Scene.FAREWELL -> {
                        Says(state.farewell.orEmpty())
                        Agree("Back to Today", state, onClick = onDone)
                    }
                }
            }
        }
    }
}

/**
 * A ring that closes round the face with the hold. When the pact is
 * closed, a second one opens outwards and fades: the moment itself.
 */
@Composable
private fun PactRing(amount: Float, closed: Boolean, color: Color, size: Dp, content: @Composable () -> Unit) {
    val burst = remember { Animatable(if (closed) 1f else 0f) }
    LaunchedEffect(closed) { if (closed) burst.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(size).drawBehind {
            val stroke = 3.dp.toPx()
            val radius = this.size.minDimension / 2 - 14.dp.toPx()
            val corner = Offset(center.x - radius, center.y - radius)
            drawCircle(color.copy(alpha = 0.16f), radius, style = Stroke(stroke))
            drawArc(
                color, startAngle = -90f, sweepAngle = 360f * amount, useCenter = false,
                topLeft = corner, size = Size(radius * 2, radius * 2), style = Stroke(stroke, cap = StrokeCap.Round),
            )
            if (closed && burst.value < 1f) drawCircle(
                color.copy(alpha = 0.7f * (1f - burst.value)),
                radius * (1f + 0.14f * burst.value),
                style = Stroke(stroke * (1f + 3f * burst.value)),
            )
        },
    ) { content() }
}

/** The wish just earned, dropped on the table like a seal of wax. */
@Composable
private fun WishToken(text: String, accent: DaemonAccent) {
    var landed by rememberSaveable { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(Unit) {
        if (!landed) {
            delay(350)
            landed = true
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }
    val drop by animateFloatAsState(
        if (landed) 1f else 0f,
        spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessLow),
        label = "drop",
    )
    Surface(
        color = accent.color,
        contentColor = accent.onColor,
        shape = CircleShape,
        modifier = Modifier.graphicsLayer {
            alpha = drop.coerceIn(0f, 1f)
            val scale = 1.35f - 0.35f * drop
            scaleX = scale; scaleY = scale
            rotationZ = -7f * drop
        },
    ) {
        Column(
            Modifier.padding(horizontal = 26.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("One wish", style = MaterialTheme.typography.labelMedium)
            Text(text, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun Says(line: String) = Text(
    spoken(line),
    style = SpeechStyle,
    textAlign = TextAlign.Center,
    modifier = Modifier.fillMaxWidth(),
)

@Composable
private fun Title(text: String) = Text(
    text,
    style = MaterialTheme.typography.displaySmall,
    textAlign = TextAlign.Center,
    modifier = Modifier.fillMaxWidth().semantics { heading() },
)

@Composable
private fun Quiet(text: String) = Text(
    text,
    style = MaterialTheme.typography.bodyLarge,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    textAlign = TextAlign.Center,
    modifier = Modifier.fillMaxWidth(),
)

@Composable
private fun Agree(label: String, state: AudienceState, enabled: Boolean = true, onClick: () -> Unit) {
    val accent = state.voice.accent
    Button(
        onClick = onClick,
        enabled = enabled && !state.busy,
        colors = ButtonDefaults.buttonColors(accent.color, accent.onColor),
        modifier = Modifier.fillMaxWidth().height(56.dp),
    ) { Text(label, style = MaterialTheme.typography.titleMedium) }
}

private val dayFormat = DateTimeFormatter.ofPattern("d MMMM", Locale.ENGLISH)

@Composable
private fun Arrival(
    state: AudienceState,
    onHeld: () -> Unit,
    onLater: () -> Unit,
    onProgress: (Float) -> Unit,
) {
    val recap = state.recap ?: return
    Title(recap.major.title)
    if (recap.isRipe) Says(
        VoiceBook.say(state.voice, Slot.PACT_READY, recap.major.id, "pact" to recap.major.title)
    )
    if (recap.firstDay != null) {
        val days = if (recap.daysMet == 1) "1 day" else "${recap.daysMet} different days"
        Quiet("You came on $days, since ${LocalDay.date(recap.firstDay).format(dayFormat)}.")
    }
    if (recap.topActs.isNotEmpty()) Quiet("What you came back to most: ${recap.topActs.joinToString(", ")}.")
    if (!recap.isRipe) Quiet(
        "It isn't ripe yet: that comes at ${recap.major.ripenDays} days of company, and brings a wish. " +
            "Closing it now is still your call."
    )
    Spacer(Modifier.height(4.dp))
    HoldButton("Hold to close the pact", state.voice.accent, onHeld, onProgress = onProgress)
    TextButton(onClick = onLater) { Text("Not yet") }
}

@Composable
private fun Closed(state: AudienceState, viewModel: AudienceViewModel) {
    val closed = state.closed ?: return
    var answer by rememberSaveable { mutableStateOf("") }
    Says(closed.line)

    var boonName by rememberSaveable { mutableStateOf("") }
    val boon = state.boons.firstOrNull { it.id == state.wishBoonId }
    if (boon != null && !closed.boonIsUnnamed) {
        WishToken(boon.text, state.voice.accent)
        Says(VoiceBook.say(state.voice, Slot.WISH_EARNED, closed.closedId, "boon" to boon.text))
        if (state.boons.size > 1) {
            Quiet("One wish is yours. Which boon should hold it?")
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.boons.forEach { option ->
                    ChoiceCard(isSelected = option.id == boon.id, onClick = { viewModel.moveWish(option.id) }) {
                        Text(option.text, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
    } else if (boon != null) {
        Quiet("You've earned a wish. What would you like it to be? You can also decide later.")
        OutlinedTextField(
            value = boonName,
            onValueChange = { boonName = it.take(80) },
            label = { Text("A boon") },
            placeholder = { Text("e.g. A guilt-free rest day") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }

    Spacer(Modifier.height(4.dp))
    Says(VoiceBook.say(state.voice, Slot.AUDIENCE_QUESTION, closed.closedId))
    OutlinedTextField(
        value = answer,
        onValueChange = { answer = it },
        label = { Text("For your Scripture, if you like") },
        minLines = 3,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier.fillMaxWidth(),
    )
    Agree(if (answer.isBlank()) "Go on without writing" else "Keep it and go on", state) { viewModel.remember(answer, boonName) }
}

@Composable
private fun WhatNow(state: AudienceState, viewModel: AudienceViewModel) {
    Title("What now?")
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (state.carried.isNotEmpty()) Next("Renew it", "The same pact, for another round.", viewModel::renew)
        Next("Go deeper", "Keep it, and change the acts or how long it runs.") { viewModel.goTo(Scene.DEEPEN) }
        Next("Begin another", "A new pact. Your habits can come along.") { viewModel.goTo(Scene.NEW) }
        Next("Let it rest", "They ask for nothing until you call the pact back.", viewModel::rest)
    }
    if (state.carried.isNotEmpty()) Quiet("If you leave now, your habits simply carry on.")
}

@Composable
private fun Next(title: String, detail: String, onClick: () -> Unit) {
    ActionCard(onClick) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Ids of the carried acts that stay ticked, saved across rotation. */
@Composable
private fun rememberKept(carried: List<MinorQuest>) =
    rememberSaveable { mutableStateOf(carried.joinToString(",") { it.id.toString() }) }

private fun String.ids(): Set<Long> = split(",").mapNotNull { it.toLongOrNull() }.toSet()
private fun String.toggled(id: Long): String =
    ids().let { if (id in it) it - id else it + id }.joinToString(",")

@Composable
private fun CarriedActs(title: String, carried: List<MinorQuest>, kept: String, onChange: (String) -> Unit) {
    if (carried.isEmpty()) return
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        carried.forEach { act ->
            CheckRow(
                checked = act.id in kept.ids(),
                title = act.title,
                subtitle = MinorQuest.cadenceLongLabel(act.cadence, act.cadenceCount, act.parsedCadenceDays()),
                onToggle = { onChange(kept.toggled(act.id)) },
            )
        }
    }
}

@Composable
private fun Deepen(
    state: AudienceState,
    onAgree: (Int, Set<Long>, List<PantheonRepository.NewMinorSpec>) -> Unit,
) {
    val major = state.recap?.major ?: return
    var days by rememberSaveable {
        mutableIntStateOf(MajorQuest.RIPEN_CHOICES.firstOrNull { it > major.ripenDays } ?: major.ripenDays)
    }
    var kept by rememberKept(state.carried)
    // Reuses the library selection: one major whose acts are the additions.
    var added by rememberSaveable(stateSaver = SummonSelectionSaver) {
        mutableStateOf(SummonSelection().withBlank(major.title))
    }
    val extra = added.majors.single()
    val known = state.carried.mapNotNull { it.templateId }.toSet()
    val ideas = QuestCatalog.major(major.templateId)
        ?.let { it.repeating.filter { m -> m.templateId !in known }.take(3) + 
            it.oneOff.filter { m -> m.templateId !in known && m.templateId !in state.finished }.take(3) }.orEmpty()

    Title("Deeper into “${major.title}”")
    DurationPicker(days) { days = it }
    CarriedActs("What you already do", state.carried, kept) { kept = it }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("What you could add", style = MaterialTheme.typography.titleSmall)
        ideas.forEach { idea ->
            CheckRow(
                checked = idea.templateId in extra.minorTemplateIds,
                title = idea.title,
                subtitle = MinorQuest.cadenceLongLabel(idea.cadence, idea.cadenceCount, idea.cadenceDays),
                onToggle = {
                    val ids = extra.minorTemplateIds
                    added = SummonSelection(listOf(extra.copy(
                        minorTemplateIds = if (idea.templateId in ids) ids - idea.templateId else ids + idea.templateId,
                    )))
                },
            )
        }
        extra.customMinors.forEach { Text("${it.title}, ${MinorQuest.cadenceLabel(it.cadence).lowercase()}") }
        CustomMinorAdder(onAdd = { new: SelMinor ->
            added = SummonSelection(listOf(extra.copy(customMinors = extra.customMinors + new)))
        })
    }
    val nothing = kept.ids().isEmpty() && extra.minorCount == 0
    if (nothing) Quiet("Keep or add at least one act.")
    Agree("Agree", state, enabled = !nothing) { onAgree(days, kept.ids(), added.toMajorSpecs().single().minors) }
}

private fun SummonSelection.withBlank(title: String) =
    copy(majors = listOf(SelMajor(key = "added", templateId = null, title = title)))

@Composable
private fun Begin(state: AudienceState, onAgree: (PantheonRepository.NewMajorSpec, Set<Long>) -> Unit) {
    var selection by rememberSaveable(stateSaver = SummonSelectionSaver) { mutableStateOf(SummonSelection()) }
    var kept by rememberKept(state.carried)
    Title("What will it be?")
    MajorPickStep(theme = state.theme, selection = selection, onChange = { selection = it }, single = true)
    if (selection.majors.isNotEmpty()) MinorPickStep(selection = selection, onChange = { selection = it })
    CarriedActs("What to bring along", state.carried, kept) { kept = it }
    val ready = selection.majors.size == 1 && selection.majors.single().minorCount + kept.ids().size > 0
    Agree("Agree", state, enabled = ready) { onAgree(selection.toMajorSpecs().single(), kept.ids()) }
}
