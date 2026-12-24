package com.grcarmenaty.lifegame.ui.daily

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.grcarmenaty.lifegame.data.entities.Daemon
import com.grcarmenaty.lifegame.domain.DaemonFaceSuggestions
import com.grcarmenaty.lifegame.domain.PantheonRepository
import com.grcarmenaty.lifegame.domain.VoicePreset
import com.grcarmenaty.lifegame.domain.dialogue.VoiceBook
import com.grcarmenaty.lifegame.domain.dialogue.VoiceBook.Slot
import com.grcarmenaty.lifegame.domain.dialogue.VoiceMoments
import com.grcarmenaty.lifegame.domain.notify.NotificationAccess
import com.grcarmenaty.lifegame.domain.notify.NotificationPrefs
import com.grcarmenaty.lifegame.ui.common.DaemonPortrait
import com.grcarmenaty.lifegame.ui.common.Mood
import com.grcarmenaty.lifegame.ui.common.spoken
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
    onAudience: (Long) -> Unit,
    onNewPact: (Long) -> Unit,
    onCouncil: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    /** Set when a notification was tapped: bring this daemon into view. */
    focusDaemonId: Long? = null,
    onFocused: () -> Unit = {},
    viewModel: DailyViewModel = viewModel(factory = DailyViewModel.factory(repository)),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    LifecycleResumeEffect(viewModel) {
        viewModel.onResume()
        onPauseOrDispose { }
    }

    NoticeEffect(viewModel, snackbar)

    val permissionAsk = rememberPermissionAsk(state)
    val daemonIds = state.daemons.map { it.daemon.id }
    // Items above the first daemon, so seats and notifications can scroll.
    val leading = listOf(
        daemonIds.size > 1,
        state.homecoming != null || state.council != null || permissionAsk != null,
    ).count { it } + 1

    LaunchedEffect(focusDaemonId, daemonIds) {
        val index = daemonIds.indexOf(focusDaemonId ?: return@LaunchedEffect)
        try {
            // Coming back starts at the top, with the question waiting there.
            if (index >= 0 && state.homecoming == null) listState.animateScrollToItem(leading + index)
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
            if (!state.loading) EmptyPantheon(state.atRest, onAddDaemon, onOpenDetail, Modifier.padding(padding))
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
            // One request at a time: coming back, then the council, then
            // whether they may write.
            val home = state.homecoming
            val sunday = state.council
            if (home != null) item(key = "home") {
                Box(gap) { HomecomingCard(home) { viewModel.comeBack(home, it) } }
            } else if (sunday != null) item(key = "council") {
                Box(gap) { CouncilCard(state.daemons, onOpen = { onCouncil(sunday) }, onSkip = { viewModel.skipCouncil(sunday) }) }
            } else if (permissionAsk != null) item(key = "ask") {
                Box(gap) { PermissionCard(permissionAsk) }
            }
            items(state.daemons, key = { it.daemon.id }) { block ->
                Column(gap, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    DaemonHeading(block, onOpen = { onOpenDetail(block.daemon.id) })
                    DaemonDay(
                        block = block,
                        viewModel = viewModel,
                        onAudience = onAudience,
                        onAgreeOnPact = { onNewPact(block.daemon.id) },
                    )
                }
            }
            if (state.atRest.isNotEmpty()) item(key = "rest") { AtRest(state.atRest, onOpenDetail) }
        }
    }

    DayDialogs(viewModel, state.daemons)
}

@Composable
private fun EmptyPantheon(
    atRest: List<Daemon>,
    onSummon: () -> Unit,
    onOpen: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(32.dp),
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
        if (atRest.isNotEmpty()) {
            Spacer(Modifier.height(36.dp))
            AtRest(atRest, onOpen)
        }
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
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.medium)
                        .clickable(onClickLabel = "Go to ${block.daemon.name}, ${moodWord(block.mood)}") { onPick(index) }
                        .width(seat)
                        .padding(vertical = 6.dp),
                ) {
                    DaemonPortrait(
                        face = DaemonFaceSuggestions.faceForDaemon(block.daemon),
                        voice = block.voice,
                        size = 56.dp,
                        mood = block.mood,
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

/** Who is speaking. Tapping opens the daemon's own page. */
@Composable
private fun DaemonHeading(block: DaemonDailyBlock, onOpen: () -> Unit) {
    val accent = block.voice.accent
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClickLabel = "Open ${block.daemon.name}", onClick = onOpen)
            .padding(end = 10.dp, top = 4.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DaemonPortrait(
            face = DaemonFaceSuggestions.faceForDaemon(block.daemon),
            voice = block.voice,
            size = 72.dp,
            mood = block.mood,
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
            Text(
                text = block.bond.stage.title + if (block.leads) " · leads this week" else "",
                style = MaterialTheme.typography.labelMedium,
                color = accent.color,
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
            Text(spoken(VoiceMoments.mayICall(ask.block.voice)), style = SpeechStyle)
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


private fun moodWord(mood: Mood): String = when (mood) {
    Mood.NEAR -> "near"
    Mood.CONTENT -> "content"
    Mood.QUIET -> "quiet"
    Mood.DISTANT -> "distant"
}

// ---- Moments of the whole pantheon ----

/** The first visit after a while: one voice, three ways to go on. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomecomingCard(home: Homecoming, onAnswer: (PantheonRepository.Return) -> Unit) {
    val block = home.block
    val accent = block.voice.accent
    val slot = if (home.daysAway >= DailyViewModel.DISTANT_AFTER_DAYS) Slot.RETURN_DISTANT else Slot.RETURN_QUIET
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            DaemonPortrait(
                DaemonFaceSuggestions.faceForDaemon(block.daemon), block.voice,
                size = 104.dp, modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            Text(
                spoken(VoiceBook.say(block.voice, slot, home.daysAway, "days" to home.daysAway.toString())),
                style = SpeechStyle,
            )
            Text(
                "Nothing was lost while you were gone. How would you like to go on?",
                style = MaterialTheme.typography.bodyLarge,
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onAnswer(PantheonRepository.Return.PICK_UP) },
                    colors = ButtonDefaults.buttonColors(accent.color, accent.onColor),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Pick up where we were") }
                OutlinedButton(
                    onClick = { onAnswer(PantheonRepository.Return.SMALLER) },
                    border = BorderStroke(1.dp, accent.color),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = accent.color),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Something small today") }
                TextButton(
                    onClick = { onAnswer(PantheonRepository.Return.REST) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Let ${block.daemon.name}’s pacts rest", color = accent.color) }
            }
        }
    }
}

@Composable
private fun CouncilCard(daemons: List<DaemonDailyBlock>, onOpen: () -> Unit, onSkip: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.inverseSurface,
        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp)) {
            Row {
                daemons.take(5).forEach {
                    DaemonPortrait(
                        DaemonFaceSuggestions.faceForDaemon(it.daemon), it.voice, size = 44.dp,
                        tint = MaterialTheme.colorScheme.inverseOnSurface,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text("The council has gathered", style = MaterialTheme.typography.headlineSmall)
            Text(
                "A minute and a half about your week, and a choice for the days ahead.",
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onOpen,
                    colors = ButtonDefaults.buttonColors(
                        MaterialTheme.colorScheme.inverseOnSurface, MaterialTheme.colorScheme.inverseSurface,
                    ),
                ) { Text("Take your seat") }
                TextButton(onClick = onSkip) {
                    Text("Not this week", color = MaterialTheme.colorScheme.inverseOnSurface)
                }
            }
        }
    }
}

/** Daemons whose work is done. Still there, asking for nothing. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AtRest(daemons: List<Daemon>, onOpen: (Long) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(16.dp))
        Text("At rest", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            daemons.forEach { daemon ->
                val voice = VoicePreset.fromKey(daemon.voicePreset)
                TextButton(onClick = { onOpen(daemon.id) }) {
                    DaemonPortrait(DaemonFaceSuggestions.faceForDaemon(daemon), voice, size = 36.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(daemon.name, color = voice.accent.color)
                }
            }
        }
    }
}
