package com.grcarmenaty.lifegame.ui.daily

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.grcarmenaty.lifegame.data.entities.Boon
import com.grcarmenaty.lifegame.data.entities.MinorQuest
import com.grcarmenaty.lifegame.domain.DaemonFaceSuggestions
import com.grcarmenaty.lifegame.domain.PantheonRepository
import com.grcarmenaty.lifegame.domain.dialogue.VoiceMoments
import com.grcarmenaty.lifegame.domain.notify.NotificationAccess
import com.grcarmenaty.lifegame.domain.notify.NotificationPrefs
import com.grcarmenaty.lifegame.ui.common.DaemonPortrait
import com.grcarmenaty.lifegame.ui.theme.DaemonAccent
import com.grcarmenaty.lifegame.ui.theme.SpeechStyle
import com.grcarmenaty.lifegame.ui.theme.accent
import com.grcarmenaty.lifegame.ui.theme.pantheonTopBarColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyScreen(
    repository: PantheonRepository,
    onAddDaemon: () -> Unit,
    onOpenDetail: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    /** Set when a notification was tapped: bring this daemon into view. */
    focusDaemonId: Long? = null,
    onFocused: () -> Unit = {},
    viewModel: DailyViewModel = viewModel(factory = DailyViewModel.factory(repository)),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val boonGranted by viewModel.boonGranted.collectAsStateWithLifecycle()
    val picker by viewModel.spendPicker.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current

    LifecycleResumeEffect(viewModel) {
        viewModel.onResume()
        onPauseOrDispose { }
    }

    LaunchedEffect(viewModel) {
        viewModel.completed.collect { act ->
            // A new act replaces the previous snackbar, never queues.
            snackbar.currentSnackbarData?.dismiss()
            launch {
                val result = snackbar.showSnackbar(
                    message = act.wishEarned?.let { "A wish is yours: $it" } ?: "Done: ${act.title}",
                    actionLabel = "Undo",
                    duration = SnackbarDuration.Long,
                )
                if (result == SnackbarResult.ActionPerformed) viewModel.undo(act)
            }
        }
    }

    val permissionAsk = rememberPermissionAsk(state)
    val daemonIds = state.daemons.map { it.daemon.id }
    // Items above the first daemon, so seats and notifications can scroll.
    val leading = listOf(
        daemonIds.size > 1, permissionAsk != null, state.pendingLevelUps.isNotEmpty(),
    ).count { it } + 1

    LaunchedEffect(focusDaemonId, daemonIds) {
        val index = daemonIds.indexOf(focusDaemonId ?: return@LaunchedEffect)
        try {
            if (index >= 0) listState.animateScrollToItem(leading + index)
        } finally {
            // Also when a finger interrupts the scroll.
            if (daemonIds.isNotEmpty()) onFocused()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Today", modifier = Modifier.semantics { heading() }) },
                colors = pantheonTopBarColors(),
                actions = {
                    IconButton(onClick = onAddDaemon) {
                        Icon(Icons.Default.Add, contentDescription = "Summon another daemon")
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        if (state.daemons.isEmpty()) {
            if (!state.loading) EmptyPantheon(onAddDaemon, Modifier.padding(padding))
            return@Scaffold
        }
        // Per item rather than an arrangement, so the anchor adds no gap.
        val gap = Modifier.padding(bottom = 28.dp)
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 0.dp, bottom = 96.dp),
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            // Anchors the list at the top, so a banner that appears later
            // pushes the rest down instead of landing out of sight.
            item(key = "top") { Spacer(Modifier.height(1.dp)) }
            if (daemonIds.size > 1) item(key = "seats") {
                Box(gap) {
                    Seats(state.daemons) { index ->
                        scope.launch { listState.animateScrollToItem(leading + index) }
                    }
                }
            }
            if (permissionAsk != null) item(key = "ask") { Box(gap) { PermissionCard(permissionAsk) } }
            if (state.pendingLevelUps.isNotEmpty()) item(key = "levels") { Box(gap) {
                LevelUpBanner(
                    pending = state.pendingLevelUps,
                    onOpen = { id ->
                        viewModel.acknowledgeLevelUp(id)
                        onOpenDetail(id)
                    },
                    onAcknowledge = viewModel::acknowledgeLevelUp,
                )
            } }
            items(state.daemons, key = { it.daemon.id }) { block ->
                Box(gap) { DaemonSection(
                    block = block,
                    onComplete = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.completeMinor(it)
                    },
                    onUndo = {
                        // Its Undo would now mean something else.
                        snackbar.currentSnackbarData?.dismiss()
                        viewModel.undo(it, block.daemon.id)
                    },
                    onOpenPicker = { viewModel.openSpendPicker(block.daemon.id) },
                    onOpenDetail = { onOpenDetail(block.daemon.id) },
                ) }
            }
        }
    }

    picker?.let { pickerState ->
        AlertDialog(
            onDismissRequest = viewModel::cancelSpendPicker,
            confirmButton = {
                TextButton(onClick = viewModel::cancelSpendPicker) { Text("Not now") }
            },
            title = { Text("What ${pickerState.daemonName} owes you") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    pickerState.boons.forEach { boon ->
                        BoonPickerRow(boon = boon, onSpend = { viewModel.confirmSpend(boon.id) })
                    }
                }
            },
        )
    }

    boonGranted?.let { boon ->
        AlertDialog(
            onDismissRequest = viewModel::dismissBoon,
            confirmButton = {
                TextButton(onClick = viewModel::dismissBoon) { Text("Accept") }
            },
            title = { Text("A boon is granted") },
            text = { Text(boon, style = SpeechStyle, color = MaterialTheme.colorScheme.onSurface) },
        )
    }
}

@Composable
private fun EmptyPantheon(onSummon: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("The pantheon is quiet.", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            "Some part of your life may have something to say.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        Button(onClick = onSummon) { Text("Summon a daemon") }
    }
}

/** The pantheon, seated together. Tapping a face goes to its day. */
@Composable
private fun Seats(blocks: List<DaemonDailyBlock>, onPick: (Int) -> Unit) {
    // Room for a whole word when text is enlarged.
    val seat = 92.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.7f)
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            blocks.forEachIndexed { index, block ->
                val waiting = block.status == DayStatus.OPEN
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.medium)
                        .clickable(onClickLabel = "Go to ${block.daemon.name}") { onPick(index) }
                        .width(seat)
                        .padding(vertical = 6.dp),
                ) {
                    DaemonPortrait(
                        face = DaemonFaceSuggestions.faceForDaemon(block.daemon),
                        voice = block.voice,
                        size = 56.dp,
                        // Content daemons sit back; ones with something to ask lean in.
                        modifier = Modifier.alpha(if (waiting) 1f else 0.6f),
                    )
                    Text(
                        text = block.daemon.name,
                        style = MaterialTheme.typography.labelMedium,
                        color = block.voice.accent.color,
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DaemonSection(
    block: DaemonDailyBlock,
    onComplete: (Long) -> Unit,
    onUndo: (Long) -> Unit,
    onOpenPicker: () -> Unit,
    onOpenDetail: () -> Unit,
) {
    val accent = block.voice.accent
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .clickable(onClickLabel = "Open ${block.daemon.name}", onClick = onOpenDetail)
                // Keeps the level bar clear of the rounded corner.
                .padding(end = 10.dp, top = 4.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DaemonPortrait(
                face = DaemonFaceSuggestions.faceForDaemon(block.daemon),
                voice = block.voice,
                size = 72.dp,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = block.daemon.name,
                    style = MaterialTheme.typography.headlineMedium,
                    color = accent.color,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = block.daemon.archetype,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                LevelBar(block.level, block.levelProgress, accent)
            }
        }

        Speech(block.speech)

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (block.totalWishes > 0) {
                OutlinedButton(
                    onClick = onOpenPicker,
                    border = BorderStroke(1.dp, accent.color),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = accent.color),
                ) {
                    Text(if (block.totalWishes == 1) "1 wish to spend" else "${block.totalWishes} wishes to spend")
                }
            }
            if (block.status == DayStatus.NO_QUESTS) {
                Button(onClick = onOpenDetail) { Text("Agree on a quest") }
            }
        }

        block.majorGroups.forEach { group ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = group.majorTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                group.acts.forEach { act ->
                    ActRow(
                        act = act,
                        accent = accent,
                        onToggle = {
                            if (act.isOpen) onComplete(act.minor.id) else onUndo(act.minor.id)
                        },
                    )
                }
            }
        }
    }
}

/** What the daemon says. Fades between lines so a reply feels like one. */
@Composable
private fun Speech(text: String?) {
    AnimatedContent(
        targetState = text,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "speech",
        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 54.dp),
    ) { line ->
        if (line != null) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                line.split("\n").forEach { Text("“$it”", style = SpeechStyle) }
            }
        } else {
            Spacer(Modifier.height(54.dp))
        }
    }
}

@Composable
private fun LevelBar(level: Int, progress: Float, accent: DaemonAccent) {
    val shown by animateFloatAsState(progress, label = "level")
    val track = MaterialTheme.colorScheme.outlineVariant
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.clearAndSetSemantics {
            contentDescription = "Level $level, ${(progress * 100).toInt()}% of the way on"
        },
    ) {
        Text(
            "Level $level",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(10.dp))
        Canvas(Modifier.weight(1f).height(5.dp)) {
            val r = CornerRadius(size.height / 2)
            drawRoundRect(track, cornerRadius = r)
            if (shown > 0f) drawRoundRect(
                accent.color, size = Size((size.width * shown).coerceAtLeast(size.height), size.height), cornerRadius = r,
            )
        }
    }
}

/**
 * One act. The whole row is a checkbox: tapping an open one completes it,
 * tapping a finished one takes it back.
 */
@Composable
private fun ActRow(act: ActItem, accent: DaemonAccent, onToggle: () -> Unit) {
    val done = !act.isOpen
    val fill by animateColorAsState(if (done) accent.color else Color.Transparent, label = "check")
    val minor = act.minor
    val detail = actDetail(act)
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (done) MaterialTheme.colorScheme.outlineVariant else MaterialTheme.colorScheme.outline,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .toggleable(value = done, role = Role.Checkbox, onValueChange = { onToggle() })
                .semantics { stateDescription = if (done) "Done. Tap to undo" else "Not done" }
                .heightIn(min = 56.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CheckSeal(done, fill, accent)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = minor.title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (done) MaterialTheme.colorScheme.onSurfaceVariant
                            else MaterialTheme.colorScheme.onSurface,
                    textDecoration = if (done) TextDecoration.LineThrough else null,
                )
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun actDetail(act: ActItem): String {
    val m = act.minor
    if (m.cadence == MinorQuest.CADENCE_ONE_OFF) return "One-off"
    val cadence = MinorQuest.cadenceLongLabel(m.cadence, m.cadenceCount, m.parsedCadenceDays())
    val total = m.effectiveCount()
    // The stored counter belongs to the window it was made in; an open
    // act whose window has turned starts again from what was done today.
    val soFar = if (act.doneToday > 0) m.completionsThisWindow else null
    return if (total > 1 && soFar != null) "$cadence · $soFar of $total" else cadence
}

@Composable
private fun CheckSeal(done: Boolean, fill: Color, accent: DaemonAccent) {
    Canvas(Modifier.size(28.dp)) {
        val stroke = 2.dp.toPx()
        drawCircle(fill, radius = size.minDimension / 2)
        drawCircle(accent.color, radius = (size.minDimension - stroke) / 2, style = Stroke(stroke))
        if (done) {
            val path = Path().apply {
                moveTo(size.width * 0.29f, size.height * 0.52f)
                lineTo(size.width * 0.44f, size.height * 0.67f)
                lineTo(size.width * 0.72f, size.height * 0.36f)
            }
            drawPath(
                path, accent.onColor,
                style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}

// ---- Asking to send notifications ----

private class PermissionAsk(
    val block: DaemonDailyBlock,
    val onYes: () -> Unit,
    val onNo: () -> Unit,
)

/**
 * Non-null while the first daemon should ask, once, whether it may send
 * notifications. Android 13+ blocks them until someone asks, and the
 * request makes more sense from a daemon you've just met than from a
 * switch in Settings.
 */
@Composable
private fun rememberPermissionAsk(state: DailyState): PermissionAsk? {
    val context = LocalContext.current
    val prefs = remember { NotificationPrefs(context) }
    val scope = rememberCoroutineScope()
    val asked by prefs.permissionAsked.collectAsState(initial = true)
    val master by prefs.masterEnabled.collectAsState(initial = false)
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    val permission = NotificationAccess.permission
    val first = state.daemons.firstOrNull()
    if (permission == null || first == null || asked || !master) return null
    if (NotificationAccess.isAllowed(context)) return null
    return PermissionAsk(
        block = first,
        onYes = {
            scope.launch { prefs.setPermissionAsked() }
            launcher.launch(permission)
        },
        onNo = { scope.launch { prefs.setPermissionAsked() } },
    )
}

@Composable
private fun PermissionCard(ask: PermissionAsk) {
    val accent = ask.block.voice.accent
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp)) {
            Text(
                ask.block.daemon.name,
                style = MaterialTheme.typography.titleSmall,
                color = accent.color,
            )
            Text("“${VoiceMoments.mayICall(ask.block.voice)}”", style = SpeechStyle)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = ask.onYes,
                    colors = ButtonDefaults.buttonColors(accent.color, accent.onColor),
                ) { Text("You may") }
                TextButton(onClick = ask.onNo) { Text("Not now") }
            }
        }
    }
}

// ---- Levels and wishes ----

@Composable
private fun LevelUpBanner(
    pending: List<PendingLevelUp>,
    onOpen: (Long) -> Unit,
    onAcknowledge: (Long) -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = if (pending.size == 1) "${pending.first().daemonName} has grown closer"
                       else "${pending.size} daemons have grown closer",
                style = MaterialTheme.typography.headlineSmall,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "A good moment to add a boon, or to make an old one more generous.",
                style = MaterialTheme.typography.bodyMedium,
            )
            pending.forEach { p ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${p.daemonName}, level ${p.newLevel}",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { onOpen(p.daemonId) }) { Text("Open", color = MaterialTheme.colorScheme.onTertiaryContainer) }
                    TextButton(onClick = { onAcknowledge(p.daemonId) }) { Text("Later", color = MaterialTheme.colorScheme.onTertiaryContainer) }
                }
            }
        }
    }
}

@Composable
private fun BoonPickerRow(boon: Boon, onSpend: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = boon.text, style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = if (boon.count == 1) "1 wish" else "${boon.count} wishes",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onSpend) { Text("Claim") }
        }
    }
}
