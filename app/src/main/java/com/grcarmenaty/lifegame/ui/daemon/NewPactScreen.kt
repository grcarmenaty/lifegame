package com.grcarmenaty.lifegame.ui.daemon

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.grcarmenaty.lifegame.data.entities.Daemon
import com.grcarmenaty.lifegame.domain.LifeTheme
import com.grcarmenaty.lifegame.domain.PantheonRepository
import com.grcarmenaty.lifegame.domain.VoicePreset
import com.grcarmenaty.lifegame.ui.summoning.MajorPickStep
import com.grcarmenaty.lifegame.ui.summoning.MinorPickStep
import com.grcarmenaty.lifegame.ui.summoning.SummonSelection
import com.grcarmenaty.lifegame.ui.summoning.SummonSelectionSaver
import com.grcarmenaty.lifegame.ui.summoning.toMajorSpecs
import com.grcarmenaty.lifegame.ui.theme.accent
import com.grcarmenaty.lifegame.ui.theme.pantheonTopBarColors
import kotlinx.coroutines.launch

/** Agree on a pact with a daemon that already exists. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewPactScreen(repository: PantheonRepository, daemonId: Long, onDone: () -> Unit) {
    val daemon by produceState<Daemon?>(null) { value = repository.getDaemon(daemonId) }
    var selection by rememberSaveable(stateSaver = SummonSelectionSaver) { mutableStateOf(SummonSelection()) }
    var agreeing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val accent = VoicePreset.fromKey(daemon?.voicePreset.orEmpty()).accent
    val ready = selection.majors.singleOrNull()?.let { it.minorCount > 0 } == true

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {},
                colors = pantheonTopBarColors(),
                navigationIcon = {
                    IconButton(onClick = onDone) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
        bottomBar = {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .imePadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Button(
                    onClick = {
                        agreeing = true
                        scope.launch {
                            repository.addMajorFromCatalog(daemonId, selection.toMajorSpecs().single())
                            onDone()
                        }
                    },
                    enabled = ready && !agreeing,
                    colors = ButtonDefaults.buttonColors(accent.color, accent.onColor),
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                ) { Text("Agree", style = MaterialTheme.typography.titleMedium) }
            }
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                "What does ${daemon?.name ?: "it"} want for you?",
                style = MaterialTheme.typography.displaySmall,
                modifier = Modifier.semantics { heading() },
            )
            MajorPickStep(LifeTheme.fromKey(daemon?.theme), selection, onChange = { selection = it }, single = true)
            if (selection.majors.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                MinorPickStep(selection, onChange = { selection = it })
            }
        }
    }
}
