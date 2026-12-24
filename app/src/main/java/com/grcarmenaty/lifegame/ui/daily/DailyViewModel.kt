package com.grcarmenaty.lifegame.ui.daily

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.grcarmenaty.lifegame.data.entities.ActLog
import com.grcarmenaty.lifegame.data.entities.Boon
import com.grcarmenaty.lifegame.data.entities.BoonClaim
import com.grcarmenaty.lifegame.data.entities.CouncilRecord
import com.grcarmenaty.lifegame.data.entities.Daemon
import com.grcarmenaty.lifegame.data.entities.DaemonState
import com.grcarmenaty.lifegame.data.entities.MajorQuest
import com.grcarmenaty.lifegame.data.entities.MinorQuest
import com.grcarmenaty.lifegame.domain.AskPlanner
import com.grcarmenaty.lifegame.domain.LocalDay
import com.grcarmenaty.lifegame.domain.PantheonRepository
import com.grcarmenaty.lifegame.domain.VoicePreset
import com.grcarmenaty.lifegame.domain.bond.Bond
import com.grcarmenaty.lifegame.domain.bond.BondStage
import com.grcarmenaty.lifegame.domain.dialogue.VoiceBook
import com.grcarmenaty.lifegame.domain.dialogue.VoiceBook.Slot
import com.grcarmenaty.lifegame.domain.dialogue.VoiceMoments
import com.grcarmenaty.lifegame.ui.common.Mood
import java.util.Calendar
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
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DailyState(
    val loading: Boolean = true,
    val daemons: List<DaemonDailyBlock> = emptyList(),
    /** Set on the first visit after a while, until it is answered. */
    val homecoming: Homecoming? = null,
    /** The Sunday whose council waits for the user. */
    val council: Long? = null,
    /** Daemons thanked and laid to rest. */
    val atRest: List<Daemon> = emptyList(),
)

/** Where a daemon's day stands. Decides what it says and shows. */
enum class DayStatus {
    /** Something it asked for still waits for an answer. */
    OPEN,

    /** Everything asked is answered, and something was done. */
    DONE,

    /** Everything asked was put off. */
    LET_GO,

    /** Others speak today; its acts are there for whoever wants more. */
    HUSHED,

    /** It has a pact, but nothing falls on today. */
    RESTING,

    /** The user let all its pacts rest. */
    PAUSED,

    NO_QUESTS,
}

data class DaemonDailyBlock(
    val daemon: Daemon,
    val voice: VoicePreset,
    val bond: Bond,
    /** A stage reached and not yet celebrated. */
    val newStage: BondStage?,
    /** Chosen at council to speak first this week. */
    val leads: Boolean,
    val ownLine: String?,
    val status: DayStatus,
    val mood: Mood,
    val speech: String,
    val pacts: List<PactGroup>,
    val pausedPacts: List<MajorQuest>,
    val boons: List<Boon>,
    val claimedToday: List<String>,
    /** A claimed boon the daemon would like to hear about. */
    val askAbout: BoonClaim?,
    /** An act refused so often that the daemon asks if it still belongs. */
    val inDoubt: ActItem?,
) {
    val wishes: Int get() = boons.sumOf { it.count }
}

data class PactGroup(
    val major: MajorQuest,
    val company: Int,
    val isRipe: Boolean,
    /** What the daemon asks for today. */
    val asks: List<ActItem>,
    /** The rest of what could be done today. */
    val more: List<ActItem>,
)

data class ActItem(
    val minor: MinorQuest,
    val title: String,
    val isOpen: Boolean,
    val doneToday: Int,
    val isSmall: Boolean,
    val isDeclined: Boolean,
)

/** The closest daemon speaks first when the user comes back. */
data class Homecoming(val block: DaemonDailyBlock, val daysAway: Long)

/** Something that just happened, and how to take it back. */
class Notice(val message: String, val undo: (suspend () -> Unit)? = null)

/** The boon ritual: choosing, then holding, then hearing about it. */
data class BoonRitual(
    val daemonId: Long,
    val chosen: Boon? = null,
    val words: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class DailyViewModel(
    private val repository: PantheonRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    // Drop-oldest so rapid taps don't block; only the latest is undoable
    // from the snackbar (rows can always be tapped again).
    private val _notices = MutableSharedFlow<Notice>(
        extraBufferCapacity = 4,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val notices: SharedFlow<Notice> = _notices.asSharedFlow()

    private val _ritual = MutableStateFlow<BoonRitual?>(null)
    val ritual: StateFlow<BoonRitual?> = _ritual

    /** The act whose smallest version is being written down. */
    private val _shrinking = MutableStateFlow<ActItem?>(null)
    val shrinking: StateFlow<ActItem?> = _shrinking

    /** A daemon's reply to the latest answer, for the part of day it was made in. */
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
        // Before anything is read, so a return shows from the first frame.
        .onEach { repository.noteVisit() }

    /** One daemon's facts, before the pantheon decides who asks what. */
    private data class Facts(
        val daemon: Daemon,
        val pacts: List<Pair<MajorQuest, List<MinorQuest>>>,
        val paused: List<MajorQuest>,
        val today: List<ActLog>,
        val lastActDay: Long?,
        val company: Map<Long, Int>,
        val boons: List<Boon>,
        val claims: List<BoonClaim>,
        val state: DaemonState?,
        val bond: Bond,
    )

    val state: StateFlow<DailyState> =
        combine(repository.observeDaemons(), dayPart) { daemons, part -> daemons to part }
            .flatMapLatest { (daemons, part) ->
                val facts = if (daemons.isEmpty()) flowOf(emptyList())
                    else combine(daemons.map(::factsFlow)) { it.toList() }
                combine(facts, replies) { all, said ->
                    all to said.filterValues { it.part == part }.mapValues { it.value.line }
                }.combine(repository.observeCouncils()) { (all, said), councils -> Triple(all, said, councils) }
                    .mapLatest { (all, said, councils) -> assemble(all, said, councils, part) }
            }
            .combine(repository.observeRetired()) { state, atRest -> state.copy(atRest = atRest) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DailyState())

    /** The screen came to the foreground; "now" may have moved. */
    fun onResume() {
        resumed.tryEmit(Unit)
    }

    private fun factsFlow(daemon: Daemon): Flow<Facts> {
        val pacts = repository.observeMajors(daemon.id).flatMapLatest { majors ->
            val active = majors.filter { it.isActive }
            val paused = majors.filter { !it.completed && it.pausedAt != null }
            if (active.isEmpty()) flowOf(emptyList<Pair<MajorQuest, List<MinorQuest>>>() to paused)
            else combine(active.map { repository.observeMinors(it.id) }) { minors ->
                active.zip(minors.toList()) to paused
            }
        }
        return combine(
            pacts,
            combine(
                repository.observeActsToday(daemon.id),
                repository.observeCompanyByMajor(daemon.id),
                repository.observeLastActDay(daemon.id),
                ::Triple,
            ),
            combine(repository.observeBoons(daemon.id), repository.observeClaims(daemon.id), ::Pair),
            combine(repository.observeDaemonState(daemon.id), repository.observeBond(daemon), ::Pair),
        ) { (active, paused), (today, company, lastDay), (boons, claims), (state, bond) ->
            Facts(daemon, active, paused, today, lastDay, company, boons, claims, state, bond)
        }
    }

    private suspend fun assemble(
        all: List<Facts>, said: Map<Long, String>, councils: List<CouncilRecord>, part: String,
    ): DailyState {
        val now = clock()
        val day = LocalDay.of(now)
        val leader = councils.firstOrNull { it.leadsOn(day) }?.leaderId
        val away = all.filter { it.state?.awaySince != null }
        val asks = AskPlanner.plan(
            all.map { f ->
                AskPlanner.Seat(
                    f.daemon.id,
                    f.pacts.flatMap { it.second }.filter { repository.isAvailableOn(it, now) },
                    isLight = f.state?.lightOn == day,
                )
            },
            day,
            leader,
        )
        val blocks = all.map { f ->
            val block = block(f, asks[f.daemon.id].orEmpty().toSet(), said[f.daemon.id], part, now, day)
                .copy(leads = f.daemon.id == leader)
            // Coming back is one matter; the rest can wait until it's settled.
            if (away.isEmpty()) block else block.copy(newStage = null, askAbout = null, inDoubt = null)
        }
        val speaker = away.sortedBy { it.daemon.id }.maxByOrNull { it.bond.stage }
        return DailyState(
            loading = false,
            daemons = blocks,
            homecoming = speaker?.let { f ->
                Homecoming(blocks.first { it.daemon.id == f.daemon.id }, day - f.state!!.awaySince!!)
            },
            council = repository.councilWaiting(councils, all.map { it.daemon }).takeIf { away.isEmpty() },
        )
    }

    private suspend fun block(
        f: Facts, asks: Set<Long>, reply: String?, part: String, now: Long, day: Long,
    ): DaemonDailyBlock {
        val voice = VoicePreset.fromKey(f.daemon.voicePreset)
        val doneCount = f.today.groupingBy { it.minorId }.eachCount()
        val doneTitles = f.today.associate { it.minorId to it.title }
        val groups = f.pacts.map { (major, minors) ->
            val items = minors.mapNotNull { minor ->
                val open = repository.isMinorOpenNow(minor, now)
                // The act and its log entry arrive as separate updates; going
                // by either keeps the row from blinking out in between.
                val doneNow = minor.lastCompletedAt?.let { LocalDay.of(it) == day } == true
                val done = maxOf(doneCount[minor.id] ?: 0, if (doneNow) 1 else 0)
                val declined = minor.declinedOn == day
                if (!open && done == 0) null
                else ActItem(
                    minor = minor,
                    title = if (!open) doneTitles[minor.id] ?: minor.title else minor.titleOn(day),
                    isOpen = open && !declined,
                    doneToday = done,
                    isSmall = minor.isSmallOn(day),
                    isDeclined = declined && open,
                )
            }
            val company = repository.companyOf(major, f.company[major.id] ?: 0)
            // An extra act, once done, has earned its place in the list; and
            // an answered one stays put if the day's asks are dealt again.
            val (shown, more) = items.partition { it.minor.id in asks || it.doneToday > 0 || it.isDeclined }
            PactGroup(major, company, repository.isRipe(major, company, minors), shown, more)
        }
        val asked = groups.flatMap { it.asks }
        val status = when {
            asked.any { it.isOpen && it.minor.id in asks } -> DayStatus.OPEN
            asked.any { it.doneToday > 0 } -> DayStatus.DONE
            asked.isNotEmpty() -> DayStatus.LET_GO
            groups.any { it.more.isNotEmpty() } -> DayStatus.HUSHED
            // A pact with nothing left to do in it asks for a new one.
            f.pacts.any { (_, acts) -> acts.any { !it.completed } } -> DayStatus.RESTING
            f.paused.isNotEmpty() -> DayStatus.PAUSED
            else -> DayStatus.NO_QUESTS
        }
        val seed = f.daemon.id + part.hashCode()
        val speech = when (status) {
            DayStatus.DONE ->
                if (asked.none { it.isDeclined })
                    listOfNotNull(reply, VoiceMoments.dayClosed(voice, seed)).joinToString("\n")
                // "That's the whole list" would be untrue.
                else reply ?: repository.dailyGreeting(f.daemon.id).orEmpty()
            DayStatus.LET_GO -> listOfNotNull(reply, VoiceBook.say(voice, Slot.ALL_LET_GO, day)).joinToString("\n")
            DayStatus.RESTING -> repository.dailyGreeting(f.daemon.id, restingDay = true)
                ?: VoiceMoments.restingDay(voice)
            DayStatus.PAUSED -> reply ?: VoiceBook.say(voice, Slot.REST, day)
            // Asked only when the answer will be shown: asking uses the
            // line up. The repository keeps words that still hold.
            else -> reply ?: repository.dailyGreeting(f.daemon.id).orEmpty()
        }
        return DaemonDailyBlock(
            daemon = f.daemon,
            voice = voice,
            bond = f.bond,
            newStage = f.bond.stage.takeIf { it.ordinal > (f.state?.stageSeen ?: 0) },
            leads = false,
            ownLine = f.state?.ownLine,
            status = status,
            mood = when {
                status == DayStatus.DONE -> Mood.CONTENT
                // Nothing was asked, so silence means nothing.
                asked.isEmpty() -> Mood.NEAR
                else -> {
                    val near = listOfNotNull(
                        f.lastActDay, f.state?.nearSince, LocalDay.of(f.daemon.createdAt),
                        f.pacts.maxOfOrNull { (pact, _) -> LocalDay.of(pact.createdAt) },
                    ).max()
                    // A weekly habit isn't quiet on its sixth day.
                    val cadences = f.pacts.flatMap { it.second }.map { it.cadence }
                    val rhythm = when {
                        MinorQuest.CADENCE_DAILY in cadences -> 0
                        MinorQuest.CADENCE_WEEKLY in cadences -> 6
                        MinorQuest.CADENCE_MONTHLY in cadences -> 30
                        else -> 0
                    }
                    when {
                        day - near >= DISTANT_AFTER_DAYS + rhythm -> Mood.DISTANT
                        day - near >= QUIET_AFTER_DAYS + rhythm -> Mood.QUIET
                        else -> Mood.NEAR
                    }
                }
            },
            speech = speech,
            pacts = groups,
            pausedPacts = f.paused,
            boons = f.boons,
            claimedToday = f.claims.filter { it.day == day }.map { it.text },
            askAbout = f.claims.lastOrNull { c -> c.askFrom?.let { it <= day } == true },
            inDoubt = groups.flatMap { it.asks + it.more }
                .firstOrNull { it.minor.declinesInRow >= MinorQuest.DECLINES_BEFORE_ASKING },
        )
    }

    // ---- Answers ----

    fun complete(minorId: Long) = act {
        val done = repository.completeMinor(minorId) ?: return@act
        reply(done.daemonId, done.line)
        _notices.emit(Notice("Done: ${done.title}") {
            if (repository.undoAct(done.actId)) hush(done.daemonId)
        })
    }

    /** From a finished row: take back the latest time it was done. */
    fun undo(minorId: Long, daemonId: Long) = act {
        if (repository.undoLatestAct(minorId)) hush(daemonId)
    }

    fun decline(item: ActItem, block: DaemonDailyBlock) = act {
        repository.decline(item.minor.id)
        reply(block.daemon.id, VoiceBook.say(block.voice, Slot.NOT_TODAY, seed(item), "act" to item.title))
    }

    fun undoDecline(item: ActItem, block: DaemonDailyBlock) = act {
        repository.undoDecline(item.minor.id)
        hush(block.daemon.id)
    }

    /** The first time, the user has to say what smaller means. */
    fun smaller(item: ActItem, block: DaemonDailyBlock) {
        val known = item.minor.smallerTitle
        if (known == null) _shrinking.value = item else shrink(item, known, block)
    }

    fun shrink(item: ActItem, title: String, block: DaemonDailyBlock) = act {
        _shrinking.value = null
        if (repository.chooseSmaller(item.minor.id, title)) {
            reply(block.daemon.id, VoiceBook.say(block.voice, Slot.SMALLER, seed(item), "act" to title))
        }
    }

    fun cancelShrink() { _shrinking.value = null }

    fun backToFull(item: ActItem, block: DaemonDailyBlock) = act {
        repository.backToFull(item.minor.id)
        hush(block.daemon.id)
    }

    fun keep(item: ActItem) = act { repository.keepAct(item.minor.id) }

    fun keepAsSmaller(item: ActItem, title: String) = act { repository.keepAct(item.minor.id, asSmaller = title) }

    fun letGo(item: ActItem) = act {
        val gone = repository.deleteMinor(item.minor.id) ?: return@act
        _notices.emit(Notice("“${gone.title}” let go") {
            repository.restoreMinor(gone.copy(declinesInRow = 0))
        })
    }

    fun callBack(majorId: Long, block: DaemonDailyBlock) = act {
        repository.setPactResting(majorId, resting = false)
        reply(block.daemon.id, VoiceBook.say(block.voice, Slot.RESUME, majorId))
    }

    fun undoNotice(notice: Notice) = act { notice.undo?.invoke() }

    // ---- Boons ----

    fun openRitual(block: DaemonDailyBlock, boon: Boon? = null) {
        val ready = block.boons.filter { it.count > 0 }
        if (ready.isEmpty()) return
        _ritual.value = BoonRitual(block.daemon.id, chosen = boon ?: ready.singleOrNull())
    }

    fun chooseBoon(boon: Boon) = _ritual.update { it?.copy(chosen = boon) }

    fun claim(boon: Boon, voice: VoicePreset) = act {
        val claim = repository.claimBoon(boon.id)
        _ritual.update { current ->
            if (claim == null) null
            else current?.copy(words = VoiceBook.say(voice, Slot.CLAIM, claim.id, "boon" to claim.text))
        }
    }

    fun closeRitual() { _ritual.value = null }

    fun answerClaim(claim: BoonClaim, answer: String, block: DaemonDailyBlock) = act {
        repository.answerClaim(claim.id, answer)
        val slot = when (answer) {
            BoonClaim.GOOD -> Slot.BOON_GOOD
            BoonClaim.NOT_YET -> Slot.BOON_NOT_YET
            else -> Slot.BOON_MEH
        }
        reply(block.daemon.id, VoiceBook.say(block.voice, slot, claim.id))
    }

    // ---- Between the two of you ----

    fun celebrate(block: DaemonDailyBlock) = act {
        val boon = repository.celebrateStage(block.daemon.id) ?: return@act
        _notices.emit(Notice("A wish is yours: ${boon.text}"))
    }

    fun comeBack(home: Homecoming, answer: PantheonRepository.Return) = act {
        repository.answerReturn(home.block.daemon.id, answer)
        val slot = when (answer) {
            PantheonRepository.Return.PICK_UP -> Slot.RETURN_PICK_UP
            PantheonRepository.Return.SMALLER -> Slot.RETURN_SMALLER
            PantheonRepository.Return.REST -> Slot.RETURN_REST
        }
        reply(home.block.daemon.id, VoiceBook.say(home.block.voice, slot, LocalDay.of(clock())))
        // Without a small version on record, ask for one: "small" should mean it.
        if (answer == PantheonRepository.Return.SMALLER) {
            val left = repository.todaysAsks()[home.block.daemon.id].orEmpty()
            _shrinking.value = home.block.pacts.flatMap { it.asks + it.more }
                .firstOrNull { it.minor.id in left && it.minor.smallerTitle == null }
        }
    }

    /** A daemon at rest is called back, and says so. */
    fun wake(daemon: Daemon) = act {
        repository.callBack(daemon.id)
        reply(daemon.id, VoiceBook.say(VoicePreset.fromKey(daemon.voicePreset), Slot.CALL_BACK, LocalDay.of(clock())))
    }

    fun skipCouncil(sunday: Long) = act { repository.concludeCouncil(sunday, leaderId = null) }

    fun setOwnLine(daemonId: Long, line: String) = act { repository.setOwnLine(daemonId, line) }

    fun writeWords(chapterId: Long, text: String) = act { repository.writeWords(chapterId, text) }

    // ---- Helpers ----

    private fun act(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    private fun reply(daemonId: Long, line: String) =
        replies.update { it + (daemonId to Reply(line, dayPartKey())) }

    private fun hush(daemonId: Long) = replies.update { it - daemonId }

    private fun seed(item: ActItem): Long = LocalDay.of(clock()) + item.minor.id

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
        /** Days without an act before a daemon goes quiet. */
        const val QUIET_AFTER_DAYS = 3
        const val DISTANT_AFTER_DAYS = 7

        /** Hours at which the repository's time of day changes, plus midnight. */
        private val DAY_PART_STARTS = listOf(0, 5, 12, 17, 21)

        fun factory(repository: PantheonRepository) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                DailyViewModel(repository) as T
        }
    }
}
