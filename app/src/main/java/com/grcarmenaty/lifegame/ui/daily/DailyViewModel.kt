package com.grcarmenaty.lifegame.ui.daily

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.grcarmenaty.lifegame.data.entities.ActLog
import com.grcarmenaty.lifegame.data.entities.Boon
import com.grcarmenaty.lifegame.data.entities.Daemon
import com.grcarmenaty.lifegame.data.entities.MinorQuest
import com.grcarmenaty.lifegame.domain.CompletedAct
import com.grcarmenaty.lifegame.domain.PantheonRepository
import com.grcarmenaty.lifegame.domain.VoicePreset
import com.grcarmenaty.lifegame.domain.attention.AttentionMath
import com.grcarmenaty.lifegame.domain.dialogue.VoiceMoments
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar

data class DailyState(
    val loading: Boolean = true,
    val daemons: List<DaemonDailyBlock> = emptyList(),
    val pendingLevelUps: List<PendingLevelUp> = emptyList(),
)

/** Where a daemon's day stands. Decides what it says and shows. */
enum class DayStatus { OPEN, DONE, RESTING, NO_QUESTS }

data class DaemonDailyBlock(
    val daemon: Daemon,
    val voice: VoicePreset,
    val level: Int,
    val levelProgress: Float,
    val status: DayStatus,
    /** The daemon's words. Null for the instant before the first pick. */
    val speech: String?,
    /** Acts grouped under their parent major. */
    val majorGroups: List<MajorGroup>,
    val availableBoons: List<Boon>,
) {
    val totalWishes: Int get() = availableBoons.sumOf { it.count }
}

data class MajorGroup(
    val majorId: Long,
    val majorTitle: String,
    val acts: List<ActItem>,
)

/** An act on today's list. Finished ones stay until midnight. */
data class ActItem(
    val minor: MinorQuest,
    val isOpen: Boolean,
    val doneToday: Int,
)

/** Daemons whose computed level has risen above their `lastSeenLevel`. */
data class PendingLevelUp(
    val daemonId: Long,
    val daemonName: String,
    val newLevel: Int,
)

/** Open picker state — non-null means the spend dialog is showing. */
data class SpendPickerState(
    val daemonId: Long,
    val daemonName: String,
    val boons: List<Boon>,
)

@OptIn(ExperimentalCoroutinesApi::class)
class DailyViewModel(
    private val repository: PantheonRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    private val _boonGranted = MutableStateFlow<String?>(null)
    val boonGranted: StateFlow<String?> = _boonGranted

    private val _spendPicker = MutableStateFlow<SpendPickerState?>(null)
    val spendPicker: StateFlow<SpendPickerState?> = _spendPicker

    // Drop-oldest so rapid taps don't block; only the latest is undoable
    // from the snackbar (finished rows can always be tapped again).
    private val _completed = MutableSharedFlow<CompletedAct>(
        extraBufferCapacity = 4,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val completed: SharedFlow<CompletedAct> = _completed.asSharedFlow()

    /** A daemon's reply to the latest act, for the part of day it was made in. */
    private data class Reply(val line: String, val part: String)
    private val replies = MutableStateFlow<Map<Long, Reply>>(emptyMap())

    private val resumed = MutableSharedFlow<Unit>(
        replay = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /**
     * Identity of "now" as far as this screen cares: the local day and
     * the part of it. Everything below hangs off this, so the list and
     * the greetings roll over at midnight, at each change of day part,
     * and on returning to an app left open overnight.
     */
    private val dayPart: Flow<String> = merge(
        resumed.map { },
        flow {
            while (true) {
                emit(Unit)
                delay(millisToNextBoundary())
            }
        },
    ).map { dayPartKey() }.distinctUntilChanged()

    val state: StateFlow<DailyState> =
        combine(repository.observeDaemons(), dayPart) { daemons, part -> daemons to part }
            .flatMapLatest { (daemons, part) ->
                if (daemons.isEmpty()) flowOf(emptyList())
                else combine(daemons.map { blockFlow(it, part) }) { it.toList() }
            }
            .combine(repository.observeAllDaemonState()) { blocks, states ->
                val names = blocks.associate { it.daemon.id to it.daemon.name }
                DailyState(
                    loading = false,
                    daemons = blocks,
                    pendingLevelUps = states.mapNotNull { s ->
                        val level = AttentionMath.levelFor(s.attentionPoints)
                        val name = names[s.daemonId]
                        if (level > s.lastSeenLevel && name != null)
                            PendingLevelUp(s.daemonId, name, level)
                        else null
                    },
                )
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DailyState())

    /** The screen came to the foreground; "now" may have moved. */
    fun onResume() {
        resumed.tryEmit(Unit)
    }

    private fun blockFlow(daemon: Daemon, part: String): Flow<DaemonDailyBlock> {
        val voice = VoicePreset.fromKey(daemon.voicePreset)
        val actsToday = repository.observeActsToday(daemon.id)

        val day: Flow<Day> = repository.observeMajors(daemon.id).flatMapLatest { majors ->
                val open = majors.filter { !it.completed }
                if (open.isEmpty()) flowOf(Day(DayStatus.NO_QUESTS, emptyList()))
                else combine(
                    combine(open.map { repository.observeMinors(it.id) }) { it.toList() },
                    actsToday,
                ) { minorsByMajor, acts ->
                    val groups = open.mapIndexed { i, major ->
                        MajorGroup(major.id, major.title, todaysActs(minorsByMajor[i], acts))
                    }.filter { it.acts.isNotEmpty() }
                    val today = groups.flatMap { it.acts }
                    Day(
                        status = when {
                            today.any { it.isOpen } -> DayStatus.OPEN
                            today.isNotEmpty() -> DayStatus.DONE
                            else -> DayStatus.RESTING
                        },
                        groups = groups,
                    )
                }
            }

        val reply = replies.map { it[daemon.id]?.takeIf { r -> r.part == part }?.line }
            .distinctUntilChanged()

        // Asked only when the answer will be shown, because asking uses
        // the line up; and asked again whenever something it might
        // mention changes. The repository keeps words that still hold.
        val speech: Flow<String?> = combine(
            day, reply, repository.observeBoons(daemon.id).map { b -> b.sumOf { it.count } },
        ) { d, r, wishes -> Triple(d, r, wishes) }
            .distinctUntilChanged()
            .mapLatest { (d, r, _) ->
                when (d.status) {
                    DayStatus.DONE -> listOfNotNull(
                        r, VoiceMoments.dayClosed(voice, daemon.id + part.hashCode()),
                    ).joinToString("\n")
                    DayStatus.RESTING -> repository.dailyGreeting(daemon.id, restingDay = true)
                        ?: VoiceMoments.restingDay(voice)
                    else -> r ?: repository.dailyGreeting(daemon.id)
                }
            }
            .onStart { emit(null) }

        return combine(
            day,
            repository.observeBoons(daemon.id),
            repository.observeDaemonState(daemon.id),
            speech,
        ) { d, boons, ds, words ->
            val attention = ds?.attentionPoints ?: 0
            val level = AttentionMath.levelFor(attention)
            DaemonDailyBlock(
                daemon = daemon,
                voice = voice,
                level = level,
                // At the top there is no next level: the bar stays full.
                levelProgress = if (level >= AttentionMath.MAX_LEVEL) 1f
                                else AttentionMath.levelProgress(attention),
                status = d.status,
                speech = words,
                majorGroups = d.groups,
                availableBoons = boons.filter { it.count > 0 },
            )
        }
    }

    private data class Day(val status: DayStatus, val groups: List<MajorGroup>)

    private fun todaysActs(minors: List<MinorQuest>, acts: List<ActLog>): List<ActItem> {
        val now = clock()
        val doneCount = acts.groupingBy { it.minorId }.eachCount()
        return minors.mapNotNull { minor ->
            val open = repository.isMinorOpenNow(minor, now)
            val done = doneCount[minor.id] ?: 0
            if (open || done > 0) ActItem(minor, open, done) else null
        }
    }

    fun completeMinor(minorId: Long) {
        viewModelScope.launch {
            val act = repository.completeMinor(minorId) ?: return@launch
            replies.update { it + (act.daemonId to Reply(act.line, dayPartKey())) }
            _completed.emit(act)
        }
    }

    /** From a finished row: take back the latest time it was done. */
    fun undo(minorId: Long, daemonId: Long) {
        viewModelScope.launch {
            if (repository.undoLatestAct(minorId)) replies.update { it - daemonId }
        }
    }

    /** From the snackbar: take back exactly the act it announced. */
    fun undo(act: CompletedAct) {
        viewModelScope.launch {
            if (repository.undoAct(act.actId)) replies.update { it - act.daemonId }
        }
    }

    fun acknowledgeLevelUp(daemonId: Long) {
        viewModelScope.launch { repository.acknowledgeLevelUp(daemonId) }
    }

    fun openSpendPicker(daemonId: Long) {
        val block = state.value.daemons.firstOrNull { it.daemon.id == daemonId } ?: return
        if (block.availableBoons.isEmpty()) return
        _spendPicker.value = SpendPickerState(
            daemonId = daemonId,
            daemonName = block.daemon.name,
            boons = block.availableBoons,
        )
    }

    fun cancelSpendPicker() { _spendPicker.value = null }

    fun confirmSpend(boonId: Long) {
        viewModelScope.launch {
            val boonText = repository.spendBoon(boonId)
            _spendPicker.value = null
            if (boonText != null) _boonGranted.value = boonText
        }
    }

    fun dismissBoon() { _boonGranted.value = null }

    private fun dayPartKey(): String {
        val c = Calendar.getInstance().apply { timeInMillis = clock() }
        val part = DAY_PART_STARTS.count { it <= c.get(Calendar.HOUR_OF_DAY) }
        return "${c.get(Calendar.YEAR)}:${c.get(Calendar.DAY_OF_YEAR)}:$part"
    }

    private fun millisToNextBoundary(): Long {
        val now = clock()
        val c = Calendar.getInstance().apply { timeInMillis = now }
        val hour = c.get(Calendar.HOUR_OF_DAY)
        c.set(Calendar.HOUR_OF_DAY, DAY_PART_STARTS.firstOrNull { it > hour } ?: 24)
        c.set(Calendar.MINUTE, 0)
        c.set(Calendar.SECOND, 1)
        return (c.timeInMillis - now).coerceAtLeast(1_000L)
    }

    companion object {
        /** Hours at which the repository's time of day changes, plus midnight. */
        private val DAY_PART_STARTS = listOf(0, 5, 12, 17, 21)

        fun factory(repository: PantheonRepository) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                DailyViewModel(repository) as T
        }
    }
}
