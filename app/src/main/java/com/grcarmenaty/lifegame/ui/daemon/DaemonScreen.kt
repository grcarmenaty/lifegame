package com.grcarmenaty.lifegame.ui.daemon

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.grcarmenaty.lifegame.data.entities.Daemon
import com.grcarmenaty.lifegame.data.entities.EpicChapter
import com.grcarmenaty.lifegame.domain.DaemonFaceSuggestions
import com.grcarmenaty.lifegame.domain.LocalDay
import com.grcarmenaty.lifegame.domain.PantheonRepository
import com.grcarmenaty.lifegame.domain.VoicePreset
import com.grcarmenaty.lifegame.domain.bond.BondStage
import com.grcarmenaty.lifegame.ui.common.BondLadder
import com.grcarmenaty.lifegame.ui.common.DaemonPortrait
import com.grcarmenaty.lifegame.ui.common.spoken
import com.grcarmenaty.lifegame.ui.daily.DaemonDailyBlock
import com.grcarmenaty.lifegame.ui.daily.DaemonDay
import com.grcarmenaty.lifegame.ui.daily.DailyViewModel
import com.grcarmenaty.lifegame.ui.daily.DayDialogs
import com.grcarmenaty.lifegame.ui.daily.NoticeEffect
import com.grcarmenaty.lifegame.ui.theme.SpeechStyle
import com.grcarmenaty.lifegame.ui.theme.accent
import com.grcarmenaty.lifegame.ui.theme.pantheonTopBarColors
import java.time.format.DateTimeFormatter
import java.util.Locale

/** One daemon, met face to face. Changing it happens elsewhere. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DaemonScreen(
    repository: PantheonRepository,
    daemonId: Long,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onNewPact: () -> Unit,
    onAudience: (Long) -> Unit,
) {
    val viewModel: DailyViewModel = viewModel(factory = DailyViewModel.factory(repository))
    val state by viewModel.state.collectAsStateWithLifecycle()
    val chapters by remember(daemonId) { repository.observeEpicChapters(daemonId) }
        .collectAsStateWithLifecycle(emptyList())
    val snackbar = remember { SnackbarHostState() }
    val block = state.daemons.firstOrNull { it.daemon.id == daemonId }
    val daemon by remember(daemonId) { repository.observeDaemon(daemonId) }.collectAsStateWithLifecycle(null)

    LifecycleResumeEffect(viewModel) {
        viewModel.onResume()
        onPauseOrDispose { }
    }
    NoticeEffect(viewModel, snackbar)
    DayDialogs(viewModel, listOfNotNull(block))

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = {},
                colors = pantheonTopBarColors(),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (block != null) IconButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit ${block.daemon.name}")
                    }
                },
            )
        },
    ) { padding ->
        if (block == null) {
            daemon?.takeIf { it.retiredAt != null }?.let { resting ->
                AtRest(resting, chapters, viewModel, Modifier.padding(padding)) { viewModel.wake(resting) }
            }
            return@Scaffold
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Presence(block)
            DaemonDay(block, viewModel, onAudience = onAudience, onAgreeOnPact = onNewPact, centered = true)
            if (block.pacts.isNotEmpty()) {
                TextButton(onClick = onNewPact) { Text("Agree on another pact") }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Boons(block, viewModel)
            if (block.bond.stage == BondStage.KIN) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                OwnLine(block, viewModel)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Scripture(chapters, viewModel)
        }
    }
}

@Composable
private fun Presence(block: DaemonDailyBlock) {
    val accent = block.voice.accent
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        DaemonPortrait(DaemonFaceSuggestions.faceForDaemon(block.daemon), block.voice, size = 152.dp, mood = block.mood)
        Text(
            block.daemon.name,
            style = MaterialTheme.typography.displayMedium,
            color = accent.color,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            block.daemon.archetype,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        BondLadder(block.bond, accent)
    }
}

@Composable
private fun Section(title: String) = Text(
    title,
    style = MaterialTheme.typography.headlineSmall,
    modifier = Modifier.semantics { heading() },
)

@Composable
private fun Boons(block: DaemonDailyBlock, viewModel: DailyViewModel) {
    val accent = block.voice.accent
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Section("Boons")
        Text(
            "You earn a wish each time you see a pact through, or grow closer.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        block.boons.forEach { boon ->
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    Modifier.padding(start = 16.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(boon.text, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            when (boon.count) { 0 -> "No wishes yet"; 1 -> "1 wish"; else -> "${boon.count} wishes" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (boon.count > 0) Button(
                        onClick = { viewModel.openRitual(block, boon) },
                        colors = ButtonDefaults.buttonColors(accent.color, accent.onColor),
                    ) { Text("Claim") }
                }
            }
        }
        if (block.boons.isEmpty()) Text("None yet. Add one with the pencil above.")
    }
}

private val dayFormat = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH)

/** Kin may put a line in each other's mouth. */
@Composable
private fun OwnLine(block: DaemonDailyBlock, viewModel: DailyViewModel) {
    var writing by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Section("Your line")
        block.ownLine?.let { Text(spoken(it), style = SpeechStyle) }
        Text(
            if (block.ownLine == null) "Write something for ${block.daemon.name} to say. Some mornings, they will."
            else "${block.daemon.name} says it some mornings.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(onClick = { writing = true }) {
            Text(if (block.ownLine == null) "Write it" else "Change it")
        }
    }
    if (writing) WordsDialog(
        title = "What should ${block.daemon.name} say?",
        label = "Your line",
        initial = block.ownLine.orEmpty(),
        limit = 140,
        onDismiss = { writing = false },
        onSave = { viewModel.setOwnLine(block.daemon.id, it); writing = false },
    )
}

/** It keeps its own record; the words underneath are the user's to add. */
@Composable
private fun Scripture(chapters: List<EpicChapter>, viewModel: DailyViewModel) {
    var editing by rememberSaveable { mutableStateOf<Long?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Section("Scripture")
        if (chapters.isEmpty()) Text(
            "It begins with the first thing you two go through together.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        chapters.asReversed().forEach { chapter ->
            Column {
                Text(
                    LocalDay.date(LocalDay.of(chapter.createdAt)).format(dayFormat),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                chapter.heading?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
                if (chapter.text.isNotBlank()) Text(chapter.text, style = MaterialTheme.typography.bodyLarge)
                TextButton(
                    onClick = { editing = chapter.id },
                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 8.dp),
                    // Lines up with the text above instead of centring in a wide box.
                    modifier = Modifier.defaultMinSize(minWidth = 1.dp),
                ) { Text(if (chapter.text.isBlank()) "Add a few words" else "Edit") }
            }
        }
    }
    chapters.firstOrNull { it.id == editing }?.let { chapter ->
        WordsDialog(
            title = chapter.heading ?: "In your words",
            label = "What do you want to remember?",
            initial = chapter.text,
            limit = 2_000,
            onDismiss = { editing = null },
            onSave = { viewModel.writeWords(chapter.id, it); editing = null },
        )
    }
}

@Composable
private fun WordsDialog(
    title: String, label: String, initial: String, limit: Int, onDismiss: () -> Unit, onSave: (String) -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        // A stray tap must not throw away what was written.
        onDismissRequest = { if (text == initial) onDismiss() },
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(limit) },
                label = { Text(label) },
                minLines = 3,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = { TextButton(onClick = { onSave(text) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun AtRest(
    daemon: Daemon, chapters: List<EpicChapter>, viewModel: DailyViewModel, modifier: Modifier, onCallBack: () -> Unit,
) {
    val voice = VoicePreset.fromKey(daemon.voicePreset)
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            DaemonPortrait(DaemonFaceSuggestions.faceForDaemon(daemon), voice, size = 152.dp)
            Text(
                daemon.name,
                style = MaterialTheme.typography.displayMedium,
                color = voice.accent.color,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                "At rest since ${LocalDay.date(LocalDay.of(daemon.retiredAt ?: 0)).format(dayFormat)}",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(14.dp))
            OutlinedButton(onClick = onCallBack) { Text("Call ${daemon.name} back") }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Scripture(chapters, viewModel)
    }
}
