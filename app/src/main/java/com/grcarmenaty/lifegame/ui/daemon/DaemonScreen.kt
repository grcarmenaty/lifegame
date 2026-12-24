package com.grcarmenaty.lifegame.ui.daemon

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.grcarmenaty.lifegame.data.entities.EpicChapter
import com.grcarmenaty.lifegame.domain.DaemonFaceSuggestions
import com.grcarmenaty.lifegame.domain.LocalDay
import com.grcarmenaty.lifegame.domain.PantheonRepository
import com.grcarmenaty.lifegame.ui.common.DaemonPortrait
import com.grcarmenaty.lifegame.ui.daily.DailyViewModel
import com.grcarmenaty.lifegame.ui.daily.DaemonDailyBlock
import com.grcarmenaty.lifegame.ui.daily.DaemonDay
import com.grcarmenaty.lifegame.ui.daily.DayDialogs
import com.grcarmenaty.lifegame.ui.daily.LevelBar
import com.grcarmenaty.lifegame.ui.daily.NoticeEffect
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
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit ${block?.daemon?.name.orEmpty()}")
                    }
                },
            )
        },
    ) { padding ->
        if (block == null) return@Scaffold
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
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Scripture(chapters)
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
        LevelBar(block.level, block.levelProgress, accent)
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
            "You earn a wish each time you see a pact through.",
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

@Composable
private fun Scripture(chapters: List<EpicChapter>) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Section("Scripture")
        if (chapters.isEmpty()) Text(
            "Nothing written yet. When you close a pact, you can add a few words here.",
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
                Text(chapter.text, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}
