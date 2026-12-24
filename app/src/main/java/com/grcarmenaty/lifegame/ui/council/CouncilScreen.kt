package com.grcarmenaty.lifegame.ui.council

import android.animation.ValueAnimator
import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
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
import kotlinx.coroutines.delay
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
                            repository.concludeCouncil(sunday, id, heard = council.meeting)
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Gathered(council: PantheonRepository.CouncilSession, onChoose: (Long) -> Unit) {
    val meeting = council.meeting
    var shown by rememberSaveable { mutableIntStateOf(0) }
    val turns = meeting?.talk?.size ?: 0
    val newest = remember { BringIntoViewRequester() }
    Title("Your week")
    Constellation(council)
    Deeds(council)
    if (meeting != null) {
        Conversation(council, meeting, shown, onShown = { shown = it }, newest)
        if (shown >= turns) Chime(council, meeting, Modifier.bringIntoViewRequester(newest))
    }
    if (shown >= turns) Choice(council, onChoose)
    else TextButton(onClick = { shown = turns }) { Text("Show it all") }
}

/**
 * The talk unfolds at reading pace; a tap brings the next turn sooner.
 * All of it is there at once for screen readers and when the system's
 * animations are off, since neither can wait for a line to appear.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Conversation(
    council: PantheonRepository.CouncilSession,
    meeting: Council.Meeting,
    shown: Int,
    onShown: (Int) -> Unit,
    newest: BringIntoViewRequester,
) {
    val context = LocalContext.current
    val atOnce = remember {
        val reader = context.getSystemService(AccessibilityManager::class.java)?.isTouchExplorationEnabled == true
        reader || !ValueAnimator.areAnimatorsEnabled()
    }
    val followed = remember { mutableIntStateOf(shown) }
    LaunchedEffect(shown) {
        // Follow the talk turn by turn, once each is laid out. A jump to
        // the end or a rotation leaves the page where the reader has it.
        val stepped = shown == followed.intValue + 1
        followed.intValue = shown
        if (stepped) {
            repeat(2) { withFrameNanos { } }
            newest.bringIntoView()
        }
        if (shown >= meeting.talk.size) return@LaunchedEffect
        if (atOnce) return@LaunchedEffect onShown(meeting.talk.size)
        val previous = meeting.talk.getOrNull(shown - 1)?.text.orEmpty()
        delay((500L + previous.length * 42L).coerceAtMost(3_600L))
        onShown(shown + 1)
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.pointerInput(shown) {
            detectTapGestures { if (shown < meeting.talk.size) onShown(shown + 1) }
        },
    ) {
        meeting.talk.take(shown).forEachIndexed { i, said ->
            key(i) {
                val isNewest = i == shown - 1 && shown < meeting.talk.size
                Turn(
                    council, meeting, said,
                    modifier = if (isNewest) Modifier.bringIntoViewRequester(newest) else Modifier,
                    showsFace = meeting.talk.getOrNull(i - 1)?.daemonId != said.daemonId,
                    showsName = meeting.talk.indexOfFirst { it.daemonId == said.daemonId } == i,
                )
            }
        }
    }
}

/** One turn, on its speaker's side of the table. */
@Composable
private fun Turn(
    council: PantheonRepository.CouncilSession,
    meeting: Council.Meeting,
    said: Council.Said,
    modifier: Modifier = Modifier,
    showsFace: Boolean = true,
    showsName: Boolean = false,
) {
    val daemon = council.daemons[said.daemonId] ?: return
    val voice = VoicePreset.fromKey(daemon.voicePreset)
    val onLeft = said.daemonId == meeting.left.daemonId
    val arrival = remember { MutableTransitionState(false) }.apply { targetState = true }
    AnimatedVisibility(
        visibleState = arrival,
        enter = fadeIn() + slideInHorizontally { if (onLeft) -it / 8 else it / 8 },
    ) {
        Row(
            modifier.fillMaxWidth().padding(top = if (showsFace) 8.dp else 0.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp, if (onLeft) Alignment.Start else Alignment.End),
        ) {
            val portrait: @Composable () -> Unit = {
                if (showsFace) DaemonPortrait(DaemonFaceSuggestions.faceForDaemon(daemon), voice, size = 48.dp)
                else Spacer(Modifier.width(48.dp))
            }
            if (onLeft) portrait()
            Column(
                // Seen, the side and face say who speaks; heard, the name does.
                Modifier.weight(1f, fill = false).clearAndSetSemantics { contentDescription = "${daemon.name}: ${said.text}" },
                horizontalAlignment = if (onLeft) Alignment.Start else Alignment.End,
            ) {
                if (showsName) Text(
                    daemon.name + if (daemon.retiredAt != null) ", at rest" else "",
                    style = MaterialTheme.typography.labelMedium,
                    color = voice.accent.color,
                )
                Bubble(said.text, MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.onSurface, onLeft)
            }
            if (!onLeft) portrait()
        }
    }
}

@Composable
private fun Bubble(text: String, color: Color, ink: Color, onLeft: Boolean) = Surface(
    color = color,
    contentColor = ink,
    shape = RoundedCornerShape(
        topStart = if (onLeft) 4.dp else 18.dp, topEnd = if (onLeft) 18.dp else 4.dp,
        bottomStart = 18.dp, bottomEnd = 18.dp,
    ),
) {
    Text(text, style = SpeechStyle, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
}

/** The user's turn, if they want it. Saying nothing is fine too. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Chime(council: PantheonRepository.CouncilSession, meeting: Council.Meeting, modifier: Modifier = Modifier) {
    var said by rememberSaveable { mutableIntStateOf(-1) }
    val aside = meeting.asides.getOrNull(said)
    if (aside == null) FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        modifier = modifier.fillMaxWidth(),
    ) {
        meeting.asides.forEachIndexed { i, option ->
            OutlinedButton(onClick = { said = i }) { Text("“${option.say}”") }
        }
    } else Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Column(
            Modifier.fillMaxWidth().semantics(mergeDescendants = true) { },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("You", style = MaterialTheme.typography.labelMedium)
            Surface(
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = MaterialTheme.shapes.large,
            ) {
                Text(
                    aside.say,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
        }
        Turn(council, meeting, aside.reply)
    }
}

@Composable
private fun Choice(council: PantheonRepository.CouncilSession, onChoose: (Long) -> Unit) {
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

/** What was done, plainly, so the daemons don't have to read it out. */
@Composable
private fun Deeds(council: PantheonRepository.CouncilSession) {
    val busy = council.seats.filter { it.acts.isNotEmpty() }
    if (busy.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        busy.forEach { seat ->
            val list = seat.tally().take(4).joinToString(", ") { (title, n) -> if (n > 1) "$title ×$n" else title }
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = seat.voice.accent.color, fontWeight = FontWeight.Medium)) { append(seat.name) }
                    append("  $list")
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
    listOfNotNull(council.meeting?.left, council.meeting?.right).map { it.daemonId }.firstOrNull { it != leaderId }?.let { council.daemons[it] }?.let { other ->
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
