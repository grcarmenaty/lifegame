package com.grcarmenaty.lifegame.ui.council

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.grcarmenaty.lifegame.data.entities.Daemon
import com.grcarmenaty.lifegame.domain.Council
import com.grcarmenaty.lifegame.domain.DaemonFaceSuggestions
import com.grcarmenaty.lifegame.domain.LocalDay
import com.grcarmenaty.lifegame.domain.PantheonRepository
import com.grcarmenaty.lifegame.domain.VoicePreset
import com.grcarmenaty.lifegame.domain.dialogue.VoiceBook
import com.grcarmenaty.lifegame.domain.dialogue.VoiceBook.Slot
import com.grcarmenaty.lifegame.ui.common.ActionCard
import com.grcarmenaty.lifegame.ui.common.DaemonPortrait
import com.grcarmenaty.lifegame.ui.common.spoken
import com.grcarmenaty.lifegame.ui.theme.SpeechStyle
import com.grcarmenaty.lifegame.ui.theme.accent
import com.grcarmenaty.lifegame.ui.theme.pantheonTopBarColors
import kotlinx.coroutines.launch

/** Once a week: the days you kept company, what they say, who leads next. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CouncilScreen(repository: PantheonRepository, sunday: Long, onDone: () -> Unit) {
    val session by produceState<PantheonRepository.CouncilSession?>(null) { value = repository.openCouncil(sunday) }
    var chosen by rememberSaveable { mutableStateOf<Long?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {},
                colors = pantheonTopBarColors(),
                navigationIcon = {
                    IconButton(onClick = onDone) { Icon(Icons.Default.Close, contentDescription = "Back to Today") }
                },
            )
        },
    ) { padding ->
        val council = session ?: return@Scaffold
        AnimatedContent(
            chosen,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "council",
            modifier = Modifier.fillMaxSize().padding(padding),
        ) { leader ->
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                if (leader != null) Chosen(council, leader, onDone)
                else Gathered(council) { id ->
                    if (!busy) {
                        busy = true
                        scope.launch {
                            repository.concludeCouncil(sunday, id)
                            chosen = id
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Title(text: String) = Text(
    text,
    style = MaterialTheme.typography.displaySmall,
    modifier = Modifier.semantics { heading() },
)

@Composable
private fun Gathered(council: PantheonRepository.CouncilSession, onChoose: (Long) -> Unit) {
    Title("Your week")
    Constellation(council)
    council.talk.forEach { said -> council.daemons[said.daemonId]?.let { Speaker(it, said) } }
    // Held late, the choice starts at once.
    val late = LocalDay.of(System.currentTimeMillis()) > council.sunday
    Title(if (late) "Who leads this week?" else "Who leads next week?")
    Text(
        "They ask first, for up to three things. The others keep to one.",
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        council.seats.forEach { seat ->
            ActionCard(onClick = { onChoose(seat.daemonId) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DaemonPortrait(face(council, seat.daemonId), seat.voice, size = 52.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(seat.name, style = MaterialTheme.typography.titleMedium, color = seat.voice.accent.color)
                }
            }
        }
    }
}

private fun face(council: PantheonRepository.CouncilSession, id: Long): Int =
    DaemonFaceSuggestions.faceForDaemon(council.daemons.getValue(id))

/** Seven points a daemon, Monday to Sunday; days in company are lit and joined. */
@Composable
private fun Constellation(council: PantheonRepository.CouncilSession) {
    val week = Council.week(council.sunday)
    val faint = MaterialTheme.colorScheme.outlineVariant
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        council.seats.forEach { seat ->
            val days = seat.daysInCompany()
            val color = seat.voice.accent.color
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clearAndSetSemantics {
                    contentDescription = "${seat.name}: ${days.size} of 7 days in company"
                },
            ) {
                DaemonPortrait(face(council, seat.daemonId), seat.voice, size = 44.dp)
                Spacer(Modifier.width(12.dp))
                Canvas(Modifier.weight(1f).height(44.dp)) {
                    // A fixed, uneven sky: each daemon's stars sit a little differently.
                    fun star(i: Int): Offset {
                        val lift = Math.floorMod((seat.daemonId * 31 + i * 17) * 7919, 100L) / 100f
                        return Offset(size.width * (i + 0.5f) / 7f, size.height * (0.25f + 0.5f * lift))
                    }
                    val lit = week.mapIndexedNotNull { i, day -> i.takeIf { day in days } }
                    lit.zipWithNext { a, b ->
                        drawLine(color.copy(alpha = 0.55f), star(a), star(b), 1.5.dp.toPx(), cap = StrokeCap.Round)
                    }
                    for (i in 0..6) {
                        if (i in lit) drawCircle(color, 5.dp.toPx(), star(i))
                        else drawCircle(faint, 2.5.dp.toPx(), star(i))
                    }
                }
            }
        }
        Row(Modifier.clearAndSetSemantics { }) {
            Spacer(Modifier.width(56.dp))
            listOf("M", "T", "W", "T", "F", "S", "S").forEach {
                Text(
                    it,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun Speaker(daemon: Daemon, said: Council.Said) {
    val voice = VoicePreset.fromKey(daemon.voicePreset)
    Row {
        DaemonPortrait(DaemonFaceSuggestions.faceForDaemon(daemon), voice, size = 56.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                daemon.name + if (daemon.retiredAt != null) ", at rest, looked in" else "",
                style = MaterialTheme.typography.titleSmall,
                color = voice.accent.color,
            )
            Text(spoken(said.text), style = SpeechStyle)
        }
    }
}

@Composable
private fun Chosen(council: PantheonRepository.CouncilSession, leaderId: Long, onDone: () -> Unit) {
    val leader = council.daemons[leaderId] ?: return
    val voice = VoicePreset.fromKey(leader.voicePreset)
    val turn = council.sunday / 7
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        DaemonPortrait(DaemonFaceSuggestions.faceForDaemon(leader), voice, size = 152.dp)
        Text(
            leader.name,
            style = MaterialTheme.typography.displayMedium,
            color = voice.accent.color,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(10.dp))
        Text(
            spoken(VoiceBook.say(voice, Slot.COUNCIL_LEAD, turn)),
            style = SpeechStyle,
            textAlign = TextAlign.Center,
        )
    }
    // Whoever else spoke gives way, in character.
    council.talk.map { it.daemonId }.firstOrNull { it != leaderId }?.let { council.daemons[it] }?.let { other ->
        val line = VoiceBook.say(
            VoicePreset.fromKey(other.voicePreset), Slot.COUNCIL_YIELD, turn, "other" to leader.name,
        )
        Speaker(other, Council.Said(other.id, line))
    }
    Button(
        onClick = onDone,
        colors = ButtonDefaults.buttonColors(voice.accent.color, voice.accent.onColor),
        modifier = Modifier.fillMaxWidth().height(56.dp),
    ) { Text("Back to Today", style = MaterialTheme.typography.titleMedium) }
}
