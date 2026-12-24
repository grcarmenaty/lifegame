package com.grcarmenaty.lifegame.ui.summoning

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.grcarmenaty.lifegame.domain.BoonSuggestions
import com.grcarmenaty.lifegame.domain.DaemonFaceCatalog
import com.grcarmenaty.lifegame.domain.DaemonFaceSuggestions
import com.grcarmenaty.lifegame.domain.DaemonNameSuggestions
import com.grcarmenaty.lifegame.domain.LifeTheme
import com.grcarmenaty.lifegame.domain.PantheonRepository
import com.grcarmenaty.lifegame.domain.VoicePreset
import com.grcarmenaty.lifegame.ui.common.DaemonPortrait
import com.grcarmenaty.lifegame.ui.common.FacePicker
import com.grcarmenaty.lifegame.ui.common.ThemePicker
import com.grcarmenaty.lifegame.ui.common.VoicePresetPicker
import com.grcarmenaty.lifegame.ui.theme.SpeechStyle
import com.grcarmenaty.lifegame.ui.theme.accent
import com.grcarmenaty.lifegame.ui.theme.pantheonTopBarColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SummoningScreen(
    repository: PantheonRepository,
    onSummoned: (Long) -> Unit,
    /** Null when there is nowhere to go back to (first run). */
    onCancel: (() -> Unit)?,
) {
    val scope = rememberCoroutineScope()

    // rememberSaveable so configuration changes (rotation, dark-mode switch,
    // process death) don't wipe the ritual mid-flow.
    var step by rememberSaveable { mutableStateOf(0) }
    var archetype by rememberSaveable { mutableStateOf("") }
    // v0.0.12: theme key. Empty = nothing picked yet; "OTHER" = the
    // user explicitly chose Other (free text). Any LifeTheme.key
    // means the daemon will draw from that themed corpus.
    var themeKey by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    // v0.0.13: the user-chosen face's stable name. Null until they tap
    // one in the chooser; on summon we resolve null to the deterministic
    // default so what the preview showed is what the daemon keeps.
    var faceKey by rememberSaveable { mutableStateOf<String?>(null) }
    var voiceKey by rememberSaveable { mutableStateOf(VoicePreset.GENTLE_MENTOR.name) }
    var boon by rememberSaveable { mutableStateOf("") }
    var summoning by remember { mutableStateOf(false) }

    // v0.0.14: the picked majors + their minors (library or custom),
    // saveable as a single JSON blob so the ritual survives rotation.
    var selection by rememberSaveable(stateSaver = SummonSelectionSaver) {
        mutableStateOf(SummonSelection())
    }

    val voice = VoicePreset.fromKey(voiceKey)
    val canAdvance = when (step) {
        0 -> archetype.isNotBlank()
        1 -> true
        2 -> name.isNotBlank()
        3 -> selection.majors.isNotEmpty()
        4 -> selection.majors.all { it.minorCount > 0 }
        5 -> boon.isNotBlank()
        else -> false
    }

    // Back means "the previous question", not "throw the daemon away".
    BackHandler(enabled = step > 0 && !summoning) { step-- }

    val themeOfStep = LifeTheme.fromKey(themeKey)
    fun summon() {
        summoning = true
        scope.launch {
            // Resolve the face: the user's explicit pick, or the
            // deterministic default the preview showed.
            val resolvedFace = faceKey ?: DaemonFaceCatalog.nameForRes(
                DaemonFaceSuggestions.faceFor(voice, themeOfStep, faceSeed(voice, themeOfStep))
            )
            val id = repository.summonDaemon(
                name = name.trim(),
                archetype = archetype.trim(),
                voicePreset = voice,
                boonText = boon.trim(),
                majors = selection.toMajorSpecs(),
                // The chosen LifeTheme key, or null for "Other".
                theme = themeOfStep?.key,
                face = resolvedFace,
            )
            onSummoned(id)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = pantheonTopBarColors(),
                title = { Text("Summoning") },
                navigationIcon = {
                    val back: (() -> Unit)? = if (step > 0) ({ step--; Unit }) else onCancel
                    if (back != null) IconButton(onClick = back, enabled = !summoning) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = if (step > 0) "Previous step" else "Cancel",
                        )
                    }
                },
            )
        },
        // Pinned, so it is never several screens below the question.
        bottomBar = {
            StepBar(
                step = step,
                enabled = canAdvance && !summoning,
                onNext = { if (step < LAST_STEP) step++ else if (!summoning) summon() },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 24.dp)
                .verticalScroll(key(step) { rememberScrollState() }),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Spacer(Modifier.height(4.dp))
            if (step >= 2) FormingDaemon(voice, themeOfStep, faceKey, name)

            when (step) {
                0 -> Prompt(
                    question = "What part of your life is asking to be heard?",
                    helper = "Pick a theme — the daemon's dialogue is tuned to it. " +
                        "Or pick \"Other\" and write your own.",
                ) {
                    ThemePicker(
                        selectedKey = themeKey,
                        onPick = { picked ->
                            val newKey = picked?.key ?: "OTHER"
                            // Quests picked from another theme's library
                            // would follow along unseen; keep only the
                            // ones the user wrote.
                            if (newKey != themeKey) selection = selection.withoutCatalogMajors()
                            themeKey = newKey
                            // Themed daemons take the theme's archetype text
                            // silently; only "Other" asks for free text.
                            archetype = picked?.archetypeText ?: ""
                            // Auto-advance on a real theme pick; "Other"
                            // stays put so the user can type what it means.
                            if (picked != null) step = 1
                        },
                    )
                    if (themeKey == "OTHER") {
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = archetype,
                            onValueChange = { archetype = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("e.g. my body, my craft, my finances") },
                            label = { Text("What it represents") },
                        )
                    }
                }
                1 -> Prompt(
                    question = "How does it speak?",
                    helper = "Pick a voice. You can change it later.",
                ) {
                    // Auto-advance to naming once a voice is chosen.
                    VoicePresetPicker(
                        selected = voice,
                        onSelect = { voiceKey = it.name; step = 2 },
                    )
                }
                2 -> Prompt(
                    question = "Give it a name and a face.",
                    helper = "Tap a name suggestion or write your own, then pick a face.",
                ) {
                    val pickedTheme = LifeTheme.fromKey(themeKey)
                    val names = DaemonNameSuggestions.forPair(voice, pickedTheme)
                    val selectedRes = DaemonFaceCatalog.resForName(faceKey)
                        ?: DaemonFaceSuggestions.faceFor(voice, pickedTheme, faceSeed(voice, pickedTheme))
                    if (names.isNotEmpty()) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            names.forEach { suggestion ->
                                OutlinedButton(onClick = { name = suggestion }) {
                                    Text(suggestion)
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Anything you like.") },
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Face",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FacePicker(
                        preset = voice,
                        theme = pickedTheme,
                        selectedRes = selectedRes,
                        onSelect = { faceName, _ -> faceKey = faceName },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                3 -> Prompt(
                    question = "What does it want for you?",
                    helper = "This is your first pact: something to work towards together " +
                        "over the next few weeks.",
                ) {
                    MajorPickStep(
                        theme = LifeTheme.fromKey(themeKey),
                        selection = selection,
                        onChange = { selection = it },
                        single = true,
                    )
                }
                4 -> Prompt(
                    question = "What small acts will feed it?",
                    helper = if (selection.majors.all { it.templateId == null })
                        "Write at least one small act. Three is a good start."
                    else "Three is a good start. They're ticked already; " +
                        "swap any that don't fit.",
                ) {
                    MinorPickStep(
                        selection = selection,
                        onChange = { selection = it },
                    )
                }
                5 -> Prompt(
                    question = "What favor will it grant you for the work?",
                    helper = "This is a boon. You earn one each time you see a pact through.",
                ) {
                    // Per-archetype "stay small" advice in the daemon's
                    // own voice, not product tone. Council outcome:
                    // Ally polish + user decision (5).
                    Text(
                        text = "“${voice.staySmallBoonAdvice}”",
                        style = SpeechStyle,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    val boonIdeas = BoonSuggestions.forTheme(LifeTheme.fromKey(themeKey))
                    if (boonIdeas.isNotEmpty()) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            boonIdeas.forEach { idea ->
                                OutlinedButton(onClick = { boon = idea }) { Text(idea) }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                    OutlinedTextField(
                        value = boon,
                        onValueChange = { boon = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("e.g. A guilt-free rest day") },
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

private const val LAST_STEP = 5

/** No daemon id exists yet, so the default face varies by the pair. */
private fun faceSeed(voice: VoicePreset, theme: LifeTheme?): Long =
    (voice.name + (theme?.key ?: "OTHER")).hashCode().toLong()

/** The daemon taking shape, from the moment it has a voice. */
@Composable
private fun FormingDaemon(voice: VoicePreset, theme: LifeTheme?, faceKey: String?, name: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        DaemonPortrait(
            face = DaemonFaceCatalog.resForName(faceKey)
                ?: DaemonFaceSuggestions.faceFor(voice, theme, faceSeed(voice, theme)),
            voice = voice,
            size = 72.dp,
        )
        Spacer(Modifier.width(12.dp))
        Column {
            Text(
                text = name.ifBlank { "…" },
                style = MaterialTheme.typography.headlineMedium,
                color = voice.accent.color,
            )
            Text(
                text = voice.displayName,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StepBar(step: Int, enabled: Boolean, onNext: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            // Rises with the keyboard; edge-to-edge windows don't resize.
            .imePadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = "Step ${step + 1} of ${LAST_STEP + 1}",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = onNext, enabled = enabled) {
            Text(if (step < LAST_STEP) "Next" else "Summon")
        }
    }
}

@Composable
private fun Prompt(
    question: String,
    helper: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = question,
            style = MaterialTheme.typography.displaySmall,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = helper,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        content()
    }
}

