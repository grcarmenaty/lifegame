package com.grcarmenaty.lifegame.ui.daemon

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.grcarmenaty.lifegame.data.entities.Boon
import com.grcarmenaty.lifegame.data.entities.MajorQuest
import com.grcarmenaty.lifegame.data.entities.MinorQuest
import com.grcarmenaty.lifegame.domain.DaemonFaceSuggestions
import com.grcarmenaty.lifegame.domain.LifeTheme
import com.grcarmenaty.lifegame.domain.PantheonRepository
import com.grcarmenaty.lifegame.domain.VoicePreset
import com.grcarmenaty.lifegame.domain.dialogue.VoiceBook
import com.grcarmenaty.lifegame.ui.common.CadencePicker
import com.grcarmenaty.lifegame.ui.common.ChoiceCard
import com.grcarmenaty.lifegame.ui.common.DaemonPortrait
import com.grcarmenaty.lifegame.ui.common.DurationPicker
import com.grcarmenaty.lifegame.ui.common.FacePicker
import com.grcarmenaty.lifegame.ui.common.ThemePicker
import com.grcarmenaty.lifegame.ui.common.VoicePresetPicker
import com.grcarmenaty.lifegame.ui.common.spoken
import com.grcarmenaty.lifegame.ui.theme.SpeechStyle
import com.grcarmenaty.lifegame.ui.theme.pantheonTopBarColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DaemonEditScreen(
    repository: PantheonRepository,
    daemonId: Long,
    onBack: () -> Unit,
    onVanished: () -> Unit,
    onNewPact: () -> Unit,
    onAudience: (Long) -> Unit,
) {
    val viewModel: DaemonEditViewModel = viewModel(factory = DaemonEditViewModel.factory(repository, daemonId))
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current

    var actId by rememberSaveable { mutableStateOf<Long?>(null) }
    var pactId by rememberSaveable { mutableStateOf<Long?>(null) }
    var addActTo by rememberSaveable { mutableStateOf<Long?>(null) }
    var boonId by rememberSaveable { mutableStateOf<Long?>(null) }
    var addingBoon by rememberSaveable { mutableStateOf(false) }
    var changingTheme by rememberSaveable { mutableStateOf(false) }
    var vanishing by rememberSaveable { mutableStateOf(false) }
    var thanking by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.notices.collect { notice ->
            snackbar.currentSnackbarData?.dismiss()
            launch {
                val result = snackbar.showSnackbar(notice.message, actionLabel = "Undo", duration = SnackbarDuration.Long)
                if (result == SnackbarResult.ActionPerformed) viewModel.undo(notice)
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(state.daemon?.name.orEmpty()) },
                colors = pantheonTopBarColors(),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        val daemon = state.daemon ?: return@Scaffold
        val voice = VoicePreset.fromKey(daemon.voicePreset)
        val theme = LifeTheme.fromKey(daemon.theme)
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Changes are saved as you make them.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Section("Pacts")
            state.pacts.forEach { pact ->
                PactCard(
                    pact = pact,
                    onEdit = { pactId = pact.major.id },
                    onAddAct = { addActTo = pact.major.id },
                    onEditAct = { actId = it },
                    onRest = { viewModel.setResting(pact.major.id, pact.major.pausedAt == null) },
                    onClose = { onAudience(pact.major.id) },
                )
            }
            OutlinedButton(onClick = onNewPact) { Text("Agree on a new pact") }

            Section("Boons")
            state.boons.forEach { boon ->
                EditRow(
                    title = boon.text,
                    detail = when (boon.count) { 0 -> "No wishes yet"; 1 -> "1 wish"; else -> "${boon.count} wishes" },
                    onEdit = { boonId = boon.id },
                )
            }
            OutlinedButton(onClick = { addingBoon = true }) { Text("Add a boon") }

            Section("Who they are")
            SavedField("Name", daemon.name, blank = "They need a name.") { new -> viewModel.edit { it.copy(name = new) } }
            SavedField("What they stand for", daemon.archetype, blank = "Even one word will do.") { new ->
                viewModel.edit { it.copy(archetype = new) }
            }
            EditRow(
                title = theme?.display ?: "No theme",
                detail = "Theme: shapes what they talk about and the pacts they suggest",
                onEdit = { changingTheme = true },
            )
            VoicePresetPicker(
                selected = voice,
                onSelect = { new -> viewModel.edit { it.copy(voicePreset = new.name) } },
                collapsible = true,
            )
            FacePicker(
                preset = voice,
                theme = theme,
                selectedRes = DaemonFaceSuggestions.faceForDaemon(daemon),
                onSelect = { face, _ -> viewModel.edit { it.copy(face = face) } },
            )

            Section("Between you")
            SwitchRow(
                "Messages",
                "They may write to you when it's their turn: one message a day at most, from the whole pantheon.",
                state.daemonState?.notificationsEnabled ?: true,
                viewModel::setMessages,
            )

            Section("Farewell")
            Text(
                "When their work is done, you can thank them and lay them to rest. They keep " +
                    "their Scripture, and you can call them back.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(onClick = { thanking = true }) { Text("Thank ${daemon.name}") }
            OutlinedButton(
                onClick = { vanishing = true },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text("Vanish ${daemon.name}") }
        }
    }

    // ---- Dialogs ----

    state.pacts.firstOrNull { it.major.id == pactId }?.let { pact ->
        PactDialog(
            pact,
            onDismiss = { pactId = null },
            onSave = { viewModel.savePact(it); pactId = null },
            onDelete = { viewModel.deletePact(pact.major.id); pactId = null },
        )
    }
    state.pacts.flatMap { it.acts }.firstOrNull { it.id == actId }?.let { act ->
        ActDialog(
            act,
            onDismiss = { actId = null },
            onSave = { viewModel.saveAct(it); actId = null },
            onDelete = { viewModel.deleteAct(act.id); actId = null },
        )
    }
    addActTo?.let { majorId ->
        ActDialog(
            act = null,
            onDismiss = { addActTo = null },
            onSave = {
                viewModel.addAct(majorId, it.title, it.cadence, it.cadenceCount, it.parsedCadenceDays())
                addActTo = null
            },
        )
    }
    state.boons.firstOrNull { it.id == boonId }?.let { boon ->
        BoonDialog(
            boon,
            onDismiss = { boonId = null },
            onSave = { viewModel.editBoon(boon.id, it); boonId = null },
            onDelete = { viewModel.deleteBoon(boon.id); boonId = null },
        )
    }
    if (addingBoon) BoonDialog(null, { addingBoon = false }, onSave = { viewModel.addBoon(it); addingBoon = false })
    if (changingTheme) AlertDialog(
        onDismissRequest = { changingTheme = false },
        title = { Text("What are they about?") },
        text = {
            ThemePicker(
                selectedKey = state.daemon?.theme ?: "OTHER",
                onPick = { picked ->
                    viewModel.edit { it.copy(theme = picked?.key) }
                    changingTheme = false
                },
                modifier = Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
            )
        },
        confirmButton = { TextButton(onClick = { changingTheme = false }) { Text("Cancel") } },
    )
    val leaving = state.daemon
    if (thanking && leaving != null) {
        val voice = VoicePreset.fromKey(leaving.voicePreset)
        AlertDialog(
            onDismissRequest = { thanking = false },
            icon = { DaemonPortrait(DaemonFaceSuggestions.faceForDaemon(leaving), voice, size = 112.dp) },
            title = { Text(leaving.name) },
            text = { Text(spoken(VoiceBook.say(voice, VoiceBook.Slot.FAREWELL, leaving.id)), style = SpeechStyle) },
            confirmButton = {
                TextButton(onClick = {
                    thanking = false
                    NotificationManagerCompat.from(context).cancel(daemonId.toInt())
                    viewModel.layToRest(onVanished)
                }) { Text("Lay to rest") }
            },
            dismissButton = { TextButton(onClick = { thanking = false }) { Text("Not yet") } },
        )
    }
    if (vanishing) AlertDialog(
        onDismissRequest = { vanishing = false },
        title = { Text("Vanish ${state.daemon?.name}?") },
        text = { Text("Their pacts, boons and Scripture go with them. This can't be undone.") },
        confirmButton = {
            TextButton(onClick = {
                vanishing = false
                // A message from a daemon that is gone leads nowhere.
                NotificationManagerCompat.from(context).cancel(daemonId.toInt())
                viewModel.vanish(onVanished)
            }) { Text("Vanish", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = { vanishing = false }) { Text("Cancel") } },
    )
}

@Composable
private fun Section(title: String) = Text(
    title,
    style = MaterialTheme.typography.headlineSmall,
    modifier = Modifier.padding(top = 14.dp).semantics { heading() },
)

/** Saves every non-blank change; a blank field keeps the last good value. */
@Composable
private fun SavedField(label: String, stored: String, blank: String, onSave: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf(stored) }
    OutlinedTextField(
        value = text,
        onValueChange = {
            text = it.take(60)
            if (text.isNotBlank()) onSave(text.trim())
        },
        label = { Text(label) },
        singleLine = true,
        isError = text.isBlank(),
        supportingText = if (text.isBlank()) ({ Text(blank) }) else null,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun EditRow(title: String, detail: String, onEdit: () -> Unit) {
    Surface(
        onClick = onEdit,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Default.Edit, contentDescription = "Edit")
        }
    }
}

@Composable
private fun SwitchRow(title: String, detail: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = onChange).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = on, onCheckedChange = null)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PactCard(
    pact: PactEdit,
    onEdit: () -> Unit,
    onAddAct: () -> Unit,
    onEditAct: (Long) -> Unit,
    onRest: () -> Unit,
    onClose: () -> Unit,
) {
    val resting = pact.major.pausedAt != null
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(pact.major.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (resting) "Resting" else "${pact.company} of ${pact.major.ripenDays} days of company",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, contentDescription = "Edit ${pact.major.title}") }
            }
            pact.acts.forEach { act ->
                EditRow(
                    title = act.title,
                    detail = listOfNotNull(
                        MinorQuest.cadenceLongLabel(act.cadence, act.cadenceCount, act.parsedCadenceDays()),
                        act.smallerTitle?.let { "small: $it" },
                        "milestone".takeIf { act.id == pact.major.milestoneMinorId },
                        "done".takeIf { act.completed },
                    ).joinToString(" · "),
                    onEdit = { onEditAct(act.id) },
                )
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onAddAct) { Text("Add an act") }
                TextButton(onClick = onRest) { Text(if (resting) "Call back" else "Let it rest") }
                TextButton(onClick = onClose) { Text("Close it") }
            }
        }
    }
}

@Composable
private fun PactDialog(pact: PactEdit, onDismiss: () -> Unit, onSave: (MajorQuest) -> Unit, onDelete: () -> Unit) {
    var title by rememberSaveable { mutableStateOf(pact.major.title) }
    var days by rememberSaveable { mutableIntStateOf(pact.major.ripenDays) }
    var milestone by rememberSaveable { mutableStateOf(pact.major.milestoneMinorId) }
    val oneOffs = pact.acts.filter { it.cadence == MinorQuest.CADENCE_ONE_OFF }
    EditDialog(
        title = "This pact",
        canSave = title.isNotBlank(),
        onDismiss = onDismiss,
        onDelete = onDelete,
        onSave = { onSave(pact.major.copy(title = title.trim(), ripenDays = days, milestoneMinorId = milestone)) },
    ) {
        OutlinedTextField(title, { title = it }, label = { Text("What it's for") }, modifier = Modifier.fillMaxWidth())
        DurationPicker(days) { days = it }
        if (oneOffs.isNotEmpty()) Column(
            Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Or ripen as soon as a milestone is done", style = MaterialTheme.typography.titleSmall)
            ChoiceCard(isSelected = milestone == null, onClick = { milestone = null }) { Text("No milestone") }
            oneOffs.forEach { act ->
                ChoiceCard(isSelected = milestone == act.id, onClick = { milestone = act.id }) { Text(act.title) }
            }
        }
    }
}

@Composable
private fun ActDialog(
    act: MinorQuest?,
    onDismiss: () -> Unit,
    onSave: (MinorQuest) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    var title by rememberSaveable { mutableStateOf(act?.title.orEmpty()) }
    var small by rememberSaveable { mutableStateOf(act?.smallerTitle.orEmpty()) }
    var cadence by rememberSaveable { mutableStateOf(act?.cadence ?: MinorQuest.CADENCE_DAILY) }
    var count by rememberSaveable { mutableIntStateOf(act?.cadenceCount ?: 1) }
    var days by rememberSaveable { mutableStateOf(act?.cadenceDays.orEmpty()) }
    EditDialog(
        title = if (act == null) "A new act" else "This act",
        canSave = title.isNotBlank(),
        onDismiss = onDismiss,
        onDelete = onDelete,
        onSave = {
            val base = act ?: MinorQuest(majorQuestId = 0, title = "", cadence = cadence)
            onSave(
                base.copy(
                    title = title.trim(),
                    cadence = cadence,
                    cadenceCount = count,
                    cadenceDays = days.ifBlank { null },
                    smallerTitle = small.trim().ifBlank { null },
                    // The library's closing words described the old act.
                    templateId = base.templateId.takeIf { title.trim() == base.title },
                    fragmentOverride = base.fragmentOverride.takeIf { title.trim() == base.title },
                )
            )
        },
    ) {
        OutlinedTextField(title, { title = it }, label = { Text("Act") }, modifier = Modifier.fillMaxWidth())
        CadencePicker(
            cadence = cadence,
            cadenceCount = count,
            cadenceDays = MinorQuest.parseDaysCsv(days),
            onCadenceChange = { cadence = it },
            onCadenceCountChange = { count = it },
            onCadenceDaysChange = { days = MinorQuest.encodeDays(it).orEmpty() },
        )
        if (act != null) OutlinedTextField(
            small, { small = it },
            label = { Text("Smallest version that counts") },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun BoonDialog(boon: Boon?, onDismiss: () -> Unit, onSave: (String) -> Unit, onDelete: (() -> Unit)? = null) {
    var text by rememberSaveable { mutableStateOf(boon?.text.orEmpty()) }
    EditDialog(
        title = if (boon == null) "A new boon" else "This boon",
        canSave = text.isNotBlank(),
        onDismiss = onDismiss,
        onDelete = onDelete,
        onSave = { onSave(text) },
    ) {
        OutlinedTextField(
            text, { text = it.take(80) },
            label = { Text("The favour") },
            placeholder = { Text("e.g. A guilt-free rest day") },
            modifier = Modifier.fillMaxWidth(),
        )
        if (boon != null && boon.count > 0) Text("The wishes you've earned stay with it.")
    }
}

@Composable
private fun EditDialog(
    title: String,
    canSave: Boolean,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    onDelete: (() -> Unit)?,
    content: @Composable () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                content()
                if (onDelete != null) TextButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(6.dp))
                    Text("Remove", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = { TextButton(onClick = onSave, enabled = canSave) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
