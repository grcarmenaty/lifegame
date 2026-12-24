package com.grcarmenaty.lifegame.ui.summoning

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.grcarmenaty.lifegame.data.entities.Daemon
import com.grcarmenaty.lifegame.domain.DaemonFaceSuggestions
import com.grcarmenaty.lifegame.domain.PantheonRepository
import com.grcarmenaty.lifegame.domain.VoicePreset
import com.grcarmenaty.lifegame.ui.common.ArrivingPortrait
import com.grcarmenaty.lifegame.ui.common.spoken
import com.grcarmenaty.lifegame.ui.theme.SpeechStyle
import com.grcarmenaty.lifegame.ui.theme.accent

/** The end of the ritual: the daemon draws itself in and speaks first. */
@Composable
fun ArrivalScreen(repository: PantheonRepository, daemonId: Long, onDone: () -> Unit) {
    val meeting by produceState<Pair<Daemon, String>?>(null) {
        val daemon = repository.getDaemon(daemonId)
        if (daemon == null) onDone()
        // The same words Today will show, so nothing is said twice.
        else value = daemon to repository.dailyGreeting(daemonId, restingDay = false).orEmpty()
    }
    var here by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        val (daemon, words) = meeting ?: return@Column
        val voice = VoicePreset.fromKey(daemon.voicePreset)
        ArrivingPortrait(DaemonFaceSuggestions.faceForDaemon(daemon), voice, onDrawn = { here = true })
        AnimatedVisibility(
            visible = here,
            enter = fadeIn(tween(500)) + slideInVertically(tween(500)) { it / 6 },
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    daemon.name,
                    style = MaterialTheme.typography.displayLarge,
                    color = voice.accent.color,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() },
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    spoken(words),
                    style = SpeechStyle,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                Spacer(Modifier.height(36.dp))
                Button(
                    onClick = onDone,
                    colors = ButtonDefaults.buttonColors(voice.accent.color, voice.accent.onColor),
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                ) { Text("Let's begin", style = MaterialTheme.typography.titleMedium) }
            }
        }
    }
}
