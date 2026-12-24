package com.grcarmenaty.lifegame.domain

import com.grcarmenaty.lifegame.data.Transactor
import com.grcarmenaty.lifegame.data.dao.ActLogDao
import com.grcarmenaty.lifegame.data.dao.BoonClaimDao
import com.grcarmenaty.lifegame.data.dao.BoonDao
import com.grcarmenaty.lifegame.data.dao.CouncilDao
import com.grcarmenaty.lifegame.data.dao.DaemonDao
import com.grcarmenaty.lifegame.data.dao.DialogueDao
import com.grcarmenaty.lifegame.data.dao.EpicChapterDao
import com.grcarmenaty.lifegame.data.dao.PersonalDateDao
import com.grcarmenaty.lifegame.data.dao.QuestDao
import com.grcarmenaty.lifegame.data.entities.ActLog
import com.grcarmenaty.lifegame.data.entities.Boon
import com.grcarmenaty.lifegame.data.entities.BoonClaim
import com.grcarmenaty.lifegame.data.entities.CouncilRecord
import com.grcarmenaty.lifegame.data.entities.Daemon
import com.grcarmenaty.lifegame.data.entities.DaemonState
import com.grcarmenaty.lifegame.data.entities.EpicChapter
import com.grcarmenaty.lifegame.data.entities.MajorQuest
import com.grcarmenaty.lifegame.data.entities.MinorQuest
import com.grcarmenaty.lifegame.data.entities.PersonalDate
import com.grcarmenaty.lifegame.domain.bond.Bond
import com.grcarmenaty.lifegame.domain.bond.BondStage
import com.grcarmenaty.lifegame.domain.bond.Memories
import com.grcarmenaty.lifegame.domain.calendar.HolidayCalendar
import com.grcarmenaty.lifegame.domain.calendar.HolidayToken
import com.grcarmenaty.lifegame.domain.catalog.QuestCatalog
import com.grcarmenaty.lifegame.domain.dialogue.ConversationContext
import com.grcarmenaty.lifegame.domain.dialogue.DialogueEngine
import com.grcarmenaty.lifegame.domain.dialogue.DialogueStateStore
import com.grcarmenaty.lifegame.domain.dialogue.LineCategory
import com.grcarmenaty.lifegame.domain.dialogue.LineTier
import com.grcarmenaty.lifegame.domain.dialogue.QuestCompletion
import com.grcarmenaty.lifegame.domain.dialogue.Surface
import com.grcarmenaty.lifegame.domain.dialogue.TimeOfDay
import com.grcarmenaty.lifegame.domain.dialogue.VoiceBook
import com.grcarmenaty.lifegame.domain.dialogue.VoiceBook.Slot
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Single facade over Daemon + Quest + Boon DAOs. Encapsulates the
 * apotheosis rule (major-quest completion → daemon level-up + wish
 * accrual on the configured boon) so the UI never has to know how the
 * loop closes.
 *
 * Invariant: `boons.count` is the source of truth for available wishes.
 * Each major is a write-once trigger that increments its `wishBoonId`'s
 * count by `wishRewardCount` on completion. We never recompute wishes
 * from historical majors; deleting a boon nulls the FK on any major
 * still pointing at it (SET NULL) and historical deposits stay intact.
 */
class PantheonRepository(
    private val daemonDao: DaemonDao,
    private val questDao: QuestDao,
    private val boonDao: BoonDao,
    private val dialogueDao: DialogueDao,
    private val dialogueEngine: DialogueEngine,
    private val dialogueStateStore: DialogueStateStore,
    private val epicChapterDao: EpicChapterDao,
    private val personalDateDao: PersonalDateDao,
    private val userPrefs: UserPrefs,
    private val actLogDao: ActLogDao,
    private val boonClaimDao: BoonClaimDao,
    private val councilDao: CouncilDao,
    private val transactor: Transactor,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val greetingLock = Mutex()

    // ---- Dialogue engine integration ----

    /**
     * Build a per-pick conversation context for [daemonId]. Many fields
     * are simplified for v0.0.6 (streak / weekly aggregates default to
     * cheap-to-compute values, foreground tracking unwired) — predicates
     * that need richer context fail-closed and the engine falls back to
     * lower tiers. The fields v0.0.6 *does* compute are exactly the ones
     * the shipped corpus reads.
     */
    private suspend fun buildContext(daemon: Daemon): ConversationContext {
        val state = dialogueStateStore.ensureDaemonState(daemon.id)
        val majors = questDao.getMajorsForDaemon(daemon.id)
        val openMajors = majors.filter { !it.completed }
        val nowMs = clock()
        val recentlyClosedMajor = majors
            .filter { it.completed && it.closedAt != null }
            .maxByOrNull { it.closedAt ?: 0L }
            ?.takeIf { nowMs - (it.closedAt ?: 0L) < 24L * 3600_000L }
        val boons = boonDao.getForDaemon(daemon.id)
        val totalWishes = boons.sumOf { it.count }
        val daysSinceFirst = state.firstConversationAt?.let {
            ((nowMs - it) / (24L * 3600_000L)).toInt()
        }
        val daysSinceLast = state.lastConversationAt?.let {
            ((nowMs - it) / (24L * 3600_000L)).toInt()
        }

        // v0.0.11: wire up the previously-stubbed completion + lapse
        // counters from real DAO reads.
        val tz = TimeZone.getDefault()
        val startOfToday = startOfLocalDay(nowMs, tz)
        val startOfWeek = startOfLocalWeek(nowMs, tz)
        val minorsToday = questDao.countMinorsCompletedSince(daemon.id, startOfToday)
        val minorsThisWeek = questDao.countMinorsCompletedSince(daemon.id, startOfWeek)
        // v0.0.11: calendar token resolution. Birthday > personal > cultural.
        val cal = HolidayCalendar.localCalendar(nowMs, tz)
        val todayMonth = cal.get(Calendar.MONTH) + 1
        val todayDay = cal.get(Calendar.DAY_OF_MONTH)
        val birthdayMmDd = userPrefs.getBirthdayMonthDay()
        val isBirthdayToday = UserPrefs.parseMmDd(birthdayMmDd)?.let { (m, d) ->
            m == todayMonth && d == todayDay
        } ?: false
        val personalDateMatch = if (!isBirthdayToday) {
            personalDateDao.forMonthDay(todayMonth, todayDay)
        } else null
        val region = userPrefs.getRegion()
        val holidayToken = when {
            isBirthdayToday -> HolidayToken.BIRTHDAY
            personalDateMatch != null -> HolidayToken.PERSONAL_DATE
            else -> HolidayCalendar.tokenFor(cal, region)
        }

        // v0.0.18 specificity: first open-now minor across open majors,
        // interpolated into `{quest}` lines. Long titles read badly
        // inside a sentence, so they fall back to template-safe lines.
        // Rotates by day so the daemon doesn't name the same one forever.
        // Only what is asked today: naming something hidden behind "I can
        // do more" would send the user looking for it.
        val nameable = openAsks(daemon.id)
            .filter { it.title.isNotBlank() && it.title.length <= 60 }
        val openQuest = nameable.getOrNull(
            if (nameable.isEmpty()) 0 else cal.get(Calendar.DAY_OF_YEAR) % nameable.size
        )

        return ConversationContext(
            daemonId = daemon.id,
            daemonName = daemon.name,
            archetypeKey = daemon.voicePreset,
            level = bondOf(daemon, state).stage.ordinal,
            openMajors = openMajors,
            recentlyClosedMajor = recentlyClosedMajor,
            recentlyCompletedMinors = emptyList(),       // still deferred
            minorsCompletedToday = minorsToday,
            minorsCompletedThisWeek = minorsThisWeek,
            totalWishesAvailable = totalWishes,
            recentlySpentBoonText = null,                // still deferred
            conversationsHad = state.conversationsHad,
            daysSinceLastConversation = daysSinceLast,
            daysSinceFirstConversation = daysSinceFirst,
            majorsClosedTotal = state.majorsClosedTotal,
            wishesSpentTotal = state.wishesSpentTotal,
            dayOfWeek = cal.get(Calendar.DAY_OF_WEEK),
            timeOfDay = timeOfDay(cal.get(Calendar.HOUR_OF_DAY)),
            holidayToken = holidayToken,
            personalDateLabel = personalDateMatch?.label,
            theme = daemon.theme,
            openQuestTitle = openQuest?.titleOn(LocalDay.of(nowMs))?.trim(),
            openQuestMinorId = openQuest?.id,
            hourOfDay = cal.get(Calendar.HOUR_OF_DAY),
            nowMillis = nowMs,
        )
    }

    private fun startOfLocalDay(nowMs: Long, tz: TimeZone): Long {
        val c = Calendar.getInstance(tz)
        c.timeInMillis = nowMs
        c.set(Calendar.HOUR_OF_DAY, 0)
        c.set(Calendar.MINUTE, 0)
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    private fun startOfLocalWeek(nowMs: Long, tz: TimeZone): Long {
        val c = Calendar.getInstance(tz)
        c.timeInMillis = nowMs
        c.set(Calendar.HOUR_OF_DAY, 0)
        c.set(Calendar.MINUTE, 0)
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        // Roll back to the first day of this week per locale's firstDayOfWeek.
        while (c.get(Calendar.DAY_OF_WEEK) != c.firstDayOfWeek) {
            c.add(Calendar.DAY_OF_MONTH, -1)
        }
        return c.timeInMillis
    }

    // ---- Nudge worker support (v0.0.7) ----

    data class DaemonNudgeRow(
        val daemonId: Long,
        val daemonName: String,
        val notificationsEnabled: Boolean,
        val lastNudgeAt: Long?,
        /** One of today's asks is still open. */
        val hasOpenQuest: Boolean,
        /** It has a pact that isn't resting. */
        val hasActivePact: Boolean,
        val stage: BondStage,
    )

    /**
     * Daemons the nudge worker should consider. Lazy-creates the
     * `daemon_state` row for daemons that don't have one yet so the
     * default `notificationsEnabled = true` lights up.
     */
    suspend fun allDaemonsForNudge(): List<DaemonNudgeRow> {
        return daemonDao.getActive().map { d ->
            val state = dialogueStateStore.ensureDaemonState(d.id)
            DaemonNudgeRow(
                daemonId = d.id,
                daemonName = d.name,
                notificationsEnabled = state.notificationsEnabled,
                lastNudgeAt = state.lastNudgeAt,
                hasOpenQuest = openAsks(d.id).isNotEmpty(),
                hasActivePact = questDao.getMajorsForDaemon(d.id).any { it.isActive },
                stage = bondOf(d, state).stage,
            )
        }
    }

    /** What a message says: every other day something tied to the day. */
    suspend fun pickNudgeLine(daemonId: Long): String? {
        val daemon = daemonDao.getById(daemonId) ?: return null
        val turn = LocalDay.of(clock()) + daemonId
        val fromEngine = if (turn % 2 == 0L) pickInline(daemonId, LineCategory.NUDGE) else null
        return fromEngine ?: VoiceBook.say(VoicePreset.fromKey(daemon.voicePreset), Slot.NUDGE, turn / 2)
    }

    suspend fun letterFrom(daemonId: Long): String? = daemonDao.getById(daemonId)?.let {
        VoiceBook.say(VoicePreset.fromKey(it.voicePreset), Slot.LETTER, LocalDay.of(clock()) / 7)
    }

    /** Local day the user last opened the app. */
    suspend fun lastVisitDay(): Long? = dialogueDao.allDaemonState().mapNotNull { it.lastVisitDay }.maxOrNull()

    suspend fun recordNudgeShown(daemonId: Long) {
        dialogueDao.recordNudge(daemonId, clock())
    }

    suspend fun setNotificationsEnabled(daemonId: Long, enabled: Boolean) {
        dialogueStateStore.ensureDaemonState(daemonId)
        dialogueDao.setNotificationsEnabled(daemonId, enabled)
    }

    /**
     * Engine pick + mark-played. Returns the rendered text or null if no
     * eligible line. Callers fall back to [VoicePreset] templated lines.
     *
     * v0.0.11: personal-date lines may contain the `{label}` placeholder,
     * which we substitute with the matched [PersonalDate.label]. Safe
     * because the label is the user's own input; never an arbitrary
     * source.
     */
    suspend fun pickInline(daemonId: Long, category: LineCategory): String? {
        val daemon = daemonDao.getById(daemonId) ?: return null
        return pickInline(daemonId, category, buildContext(daemon))
    }

    private suspend fun pickInline(
        daemonId: Long,
        category: LineCategory,
        ctx: ConversationContext,
    ): String? {
        val state = dialogueStateStore.loadState(daemonId)
        val line = dialogueEngine.pickFor(category, Surface.INLINE, ctx, state) ?: return null
        dialogueStateStore.markPlayed(daemonId, line, Surface.INLINE)
        return renderLine(line.text, ctx)
    }

    private fun renderLine(text: String, ctx: ConversationContext): String {
        var rendered = text
        ctx.personalDateLabel?.let { rendered = rendered.replace("{label}", it) }
        // {quest} lines are gated on HasOpenQuest, so the title is
        // present whenever the placeholder is; both are user-authored
        // (or catalog) text, never an arbitrary source.
        ctx.openQuestTitle?.let { rendered = rendered.replace("{quest}", it) }
        return rendered
    }

    /**
     * What the daemon says on the Daily screen right now.
     *
     * One pick per part of the day, stored on `daemon_state`: reopening
     * the app, or the process dying, shows the same words instead of
     * burning another line. It is re-picked when the part of day or the
     * voice changes, or when what it says has stopped being true.
     *
     * Call it only when the words will be shown: picking marks the line
     * as played. On a day with nothing scheduled pass [restingDay]; then
     * only something worth interrupting for (a birthday, the first
     * meeting, a memory) is returned, and null otherwise.
     */
    suspend fun dailyGreeting(daemonId: Long, restingDay: Boolean = false): String? =
        // Not cancellable: a line marked as played must also be stored.
        withContext(NonCancellable) { greetingLock.withLock {
            val daemon = daemonDao.getById(daemonId) ?: return@withLock null
            val state = dialogueStateStore.ensureDaemonState(daemonId)
            val now = clock()
            val cal = HolidayCalendar.localCalendar(now)
            val key = listOf(
                cal.get(Calendar.YEAR), cal.get(Calendar.DAY_OF_YEAR),
                timeOfDay(cal.get(Calendar.HOUR_OF_DAY)), daemon.voicePreset,
            ).joinToString(":")
            val ctx = buildContext(daemon)
            state.greetingText?.let {
                if (state.greetingKey == key && stillTrue(state, it, ctx)) return@withLock it
            }

            val line = dialogueEngine.pickFor(
                LineCategory.OPENER, Surface.INLINE, ctx, dialogueStateStore.loadState(daemonId),
            )
            // Something is happening today, so that comes first.
            val isMoment = line != null && (line.lifeEvent || line.tier == LineTier.ESSENTIAL)
            val memory = if (isMoment) null else memoryFor(daemon, state, now)
            if (restingDay && line?.lifeEvent != true && memory == null) return@withLock null
            if (memory != null) dialogueStateStore.markSeen(daemonId, memory.id)
            else if (line != null) dialogueStateStore.markPlayed(daemonId, line, Surface.INLINE)
            val text = memory?.text ?: line?.let { renderLine(it.text, ctx) }
                ?: VoicePreset.fromKey(daemon.voicePreset).greeting(daemonId + now / DAY_MILLIS)
            dialogueDao.recordConversation(daemonId, now, startOfLocalDay(now, TimeZone.getDefault()))
            dialogueDao.saveGreeting(
                daemonId, text, key,
                minorId = ctx.openQuestMinorId.takeIf { memory == null && line != null && "{quest}" in line.text },
                lineId = memory?.id ?: line?.id,
            )
            text
        } }

    /**
     * Something only this daemon could say, on the first greeting of
     * some days. The secret waits for no such day, only for a morning
     * after the two became kin.
     */
    private suspend fun memoryFor(daemon: Daemon, state: DaemonState, now: Long): Memories.Memory? {
        val today = LocalDay.of(now)
        if (state.lastConversationAt?.let { LocalDay.of(it) == today } != false) return null
        // Under the question of coming back it would go unread.
        if (state.awaySince != null) return null
        val majors = questDao.getMajorsForDaemon(daemon.id)
        val facts = Memories.Facts(
            daemonId = daemon.id,
            voice = VoicePreset.fromKey(daemon.voicePreset),
            stage = BondStage.of(minOf(state.stageSeen, bondOf(daemon, state).stage.ordinal)),
            today = today,
            metOn = LocalDay.of(daemon.createdAt),
            // The log is younger than some friendships: with anything from
            // before it, nobody can say which act was the first.
            firstAct = actLogDao.first(daemon.id).takeIf { state.bondDaysBase == 0 && majors.none { it.companyBase > 0 } },
            recentActs = actLogDao.between(today - 60, today).filter { it.daemonId == daemon.id },
            closedPacts = majors.filter { it.completed && it.closureRewarded }, // seen through, not closed early
            claims = boonClaimDao.forDaemon(daemon.id),
            others = actLogDao.between(today - 6, today).map { it.daemonId }.distinct()
                .filter { it != daemon.id }.mapNotNull { daemonDao.getById(it) }
                .filter { it.retiredAt == null }.map { it.name },
            ownLine = state.ownLine,
        )
        val played = dialogueDao.lineSeenForDaemon(daemon.id).associate { it.lineId to it.playCount }
        return Memories.secret(facts, played)
            ?: if (Memories.isDayForOne(daemon.id, today)) Memories.pick(facts, played) else null
    }

    /** Whether a stored greeting still describes the day it is shown on. */
    private suspend fun stillTrue(state: DaemonState, text: String, ctx: ConversationContext): Boolean {
        state.greetingMinorId?.let { id ->
            val minor = questDao.getMinorById(id) ?: return false
            val major = questDao.getMajorById(minor.majorQuestId) ?: return false
            val today = LocalDay.of(ctx.nowMillis)
            if (!major.isActive || !isMinorOpenNow(minor, ctx.nowMillis)) return false
            if (minor.declinedOn == today) return false
            if (minor.titleOn(today).trim() !in text) return false // renamed, or made smaller
        }
        val line = state.greetingLineId?.let(dialogueEngine::lineById) ?: return true
        return line.stateRequirements.filter { it.canExpireWithinDayPart }.all { it.isSatisfied(ctx) }
    }

    /** Acts completed for [daemonId] since local midnight, oldest first. */
    fun observeActsToday(daemonId: Long): Flow<List<ActLog>> =
        actLogDao.observeSince(daemonId, startOfLocalDay(clock(), TimeZone.getDefault()))

    // ---- Today's asks (v0.0.20) ----

    /**
     * What an act needs to be on the table at the start of [day]: open
     * now, or already answered today. Judging by the day's start keeps
     * [AskPlanner]'s choice fixed while the user works through it.
     */
    fun isAvailableOn(minor: MinorQuest, now: Long): Boolean {
        val day = LocalDay.of(now)
        return isMinorOpenNow(minor, now) || minor.declinedOn == day ||
            minor.lastCompletedAt?.let { LocalDay.of(it) == day } == true
    }

    /** Asks per daemon for today, whether or not they are answered yet. */
    suspend fun todaysAsks(): Map<Long, List<Long>> {
        val now = clock()
        return AskPlanner.plan(
            seats = daemonDao.getActive().map { d ->
                AskPlanner.Seat(
                    d.id,
                    isLight = dialogueDao.daemonState(d.id)?.lightOn == LocalDay.of(now),
                    available = questDao.getMajorsForDaemon(d.id).filter { it.isActive }
                        .flatMap { questDao.getMinorsForMajor(it.id) }
                        .filter { isAvailableOn(it, now) },
                )
            },
            day = LocalDay.of(now),
            leader = councilDao.latest().firstOrNull { it.leadsOn(LocalDay.of(now)) }?.leaderId,
        )
    }

    /** Today's asks for [daemonId] that still wait for an answer. */
    private suspend fun openAsks(daemonId: Long): List<MinorQuest> {
        val now = clock()
        return todaysAsks()[daemonId].orEmpty()
            .mapNotNull { questDao.getMinorById(it) }
            .filter { isMinorOpenNow(it, now) && it.declinedOn != LocalDay.of(now) }
    }

    // ---- Negotiation (v0.0.20) ----

    /**
     * Do the smaller version today. [smallerTitle] is given the first
     * time and remembered; after that null reuses it.
     */
    suspend fun chooseSmaller(minorId: Long, smallerTitle: String? = null): Boolean = transactor.run {
        val minor = questDao.getMinorById(minorId) ?: return@run false
        val title = smallerTitle?.trim()?.ifBlank { null } ?: minor.smallerTitle ?: return@run false
        questDao.updateMinor(minor.copy(smallerTitle = title, smallerOn = LocalDay.of(clock()), declinedOn = null))
        true
    }

    suspend fun backToFull(minorId: Long) = transactor.run {
        questDao.getMinorById(minorId)?.let { questDao.updateMinor(it.copy(smallerOn = null)) }
        Unit
    }

    /** "Not today." Costs nothing; only the row and the tally change. */
    suspend fun decline(minorId: Long) = transactor.run {
        val today = LocalDay.of(clock())
        questDao.getMinorById(minorId)?.takeIf { it.declinedOn != today }?.let {
            questDao.updateMinor(it.copy(declinedOn = today, declinesInRow = it.declinesInRow + 1))
        }
        Unit
    }

    suspend fun undoDecline(minorId: Long) = transactor.run {
        val today = LocalDay.of(clock())
        questDao.getMinorById(minorId)?.takeIf { it.declinedOn == today }?.let {
            questDao.updateMinor(it.copy(declinedOn = null, declinesInRow = (it.declinesInRow - 1).coerceAtLeast(0)))
        }
        Unit
    }

    /** The act stays; [asSmaller] makes its small version the real one. */
    suspend fun keepAct(minorId: Long, asSmaller: String? = null) = transactor.run {
        questDao.getMinorById(minorId)?.let {
            val title = asSmaller?.trim()?.ifBlank { null }
            questDao.updateMinor(
                it.copy(
                    title = title ?: it.title,
                    // The old completion phrase described the bigger act.
                    templateId = if (title == null) it.templateId else null,
                    fragmentOverride = if (title == null) it.fragmentOverride else null,
                    smallerTitle = if (title == null) it.smallerTitle else null,
                    smallerOn = null,
                    declinesInRow = 0,
                )
            )
        }
        Unit
    }

    // ---- Personal dates (v0.0.11) ----

    fun observePersonalDates(): Flow<List<PersonalDate>> = personalDateDao.observeAll()

    suspend fun addPersonalDate(label: String, month: Int, day: Int): Long {
        val safeLabel = label.trim()
        if (safeLabel.isEmpty()) return -1L
        if (month !in 1..12 || day !in 1..31) return -1L
        return personalDateDao.insert(PersonalDate(label = safeLabel, month = month, day = day))
    }

    suspend fun deletePersonalDate(id: Long) = personalDateDao.deleteById(id)

    private fun timeOfDay(hour: Int): TimeOfDay = when (hour) {
        in 5..11 -> TimeOfDay.MORNING
        in 12..16 -> TimeOfDay.AFTERNOON
        in 17..20 -> TimeOfDay.EVENING
        else -> TimeOfDay.NIGHT
    }

    fun observeDaemons(): Flow<List<Daemon>> = daemonDao.observeActive()
    fun observeDaemon(id: Long): Flow<Daemon?> = daemonDao.observe(id)
    suspend fun daemonCount(): Int = daemonDao.count()
    suspend fun getDaemon(id: Long): Daemon? = daemonDao.getById(id)

    fun observeMajors(daemonId: Long): Flow<List<MajorQuest>> =
        questDao.observeMajorsForDaemon(daemonId)
    fun observeMinors(majorId: Long): Flow<List<MinorQuest>> =
        questDao.observeMinorsForMajor(majorId)
    fun observeBoons(daemonId: Long): Flow<List<Boon>> =
        boonDao.observeForDaemon(daemonId)

    /** Apply [change] to the daemon as stored now. Its id can't change. */
    suspend fun editDaemon(id: Long, change: (Daemon) -> Daemon) = transactor.run {
        daemonDao.getById(id)?.let { daemonDao.update(change(it).copy(id = id)) }
        Unit
    }

    suspend fun vanishDaemon(id: Long) = daemonDao.deleteById(id)

    fun observeDaemonState(daemonId: Long): Flow<DaemonState?> =
        dialogueDao.observeDaemonState(daemonId)

    // ---- The bond (v0.1.0) ----

    private fun bond(daemon: Daemon, state: DaemonState?, logged: Int): Bond {
        // Slow acts are worth several days, but never more than have passed.
        val daysSoFar = (LocalDay.of(clock()) - LocalDay.of(daemon.createdAt) + 1).coerceAtLeast(1).toInt()
        return Bond(
            days = (state?.bondDaysBase ?: 0) + logged.coerceAtMost(daysSoFar),
            pacts = (state?.pactsBase ?: 0) + (state?.majorsClosedTotal ?: 0),
        )
    }

    private suspend fun bondOf(daemon: Daemon, state: DaemonState): Bond =
        bond(daemon, state, actLogDao.companyOfDaemon(daemon.id))

    fun observeBond(daemon: Daemon): Flow<Bond> =
        combine(actLogDao.observeCompanyOfDaemon(daemon.id), dialogueDao.observeDaemonState(daemon.id)) { logged, state ->
            bond(daemon, state, logged)
        }

    /**
     * The user has seen that the two grew closer. Pays one wish for each
     * stage reached since the last time and writes it down. Returns the
     * boon that holds the wish, or null if there was nothing new.
     */
    suspend fun celebrateStage(daemonId: Long): Boon? = transactor.run {
        val daemon = daemonDao.getById(daemonId) ?: return@run null
        val state = dialogueStateStore.ensureDaemonState(daemonId)
        val stage = bondOf(daemon, state).stage
        val gained = stage.ordinal - state.stageSeen
        if (gained <= 0) return@run null
        dialogueDao.setStageSeen(daemonId, stage.ordinal)
        val boonId = boonDao.getForDaemon(daemonId).firstOrNull()?.id ?: addBoon(daemonId, UNNAMED_BOON, 0)
        boonDao.incrementCount(boonId, gained)
        writeChapter(daemonId, "Became ${stage.together}")
        boonDao.getById(boonId)
    }

    /** Kin only: a line in the user's words, for the daemon to say. */
    suspend fun setOwnLine(daemonId: Long, line: String) {
        dialogueStateStore.ensureDaemonState(daemonId)
        dialogueDao.setOwnLine(daemonId, line.trim().trim('“', '”', '"').ifBlank { null })
    }

    // ---- Coming and going (v0.1.0) ----

    /**
     * The user opened the app. After three days or more without a visit,
     * each daemon with something under way notices, once.
     */
    suspend fun noteVisit() = transactor.run {
        val today = LocalDay.of(clock())
        for (daemon in daemonDao.getActive()) {
            val state = dialogueStateStore.ensureDaemonState(daemon.id)
            val last = state.lastVisitDay
            if (last == today) continue
            val wasAway = last != null && today - last >= AWAY_AFTER_DAYS &&
                questDao.getMajorsForDaemon(daemon.id).any { it.isActive }
            // An older return left unanswered has passed; let it be.
            dialogueDao.recordVisit(daemon.id, today, awaySince = last.takeIf { wasAway })
        }
    }

    enum class Return { PICK_UP, SMALLER, REST }

    /**
     * How to go on after a while away. Picking up or going small is said
     * to the whole pantheon; resting only to [daemonId], and the next
     * daemon may then ask for itself.
     */
    suspend fun answerReturn(daemonId: Long, answer: Return) = transactor.run {
        val today = LocalDay.of(clock())
        val away = dialogueDao.allDaemonState().filter { it.awaySince != null }
        val gone = today - (away.firstOrNull { it.daemonId == daemonId }?.awaySince ?: today)
        when (answer) {
            Return.PICK_UP -> away.forEach { dialogueDao.comeNear(it.daemonId, today, lightOn = null) }
            Return.SMALLER -> {
                away.forEach { dialogueDao.comeNear(it.daemonId, today, lightOn = today) }
                val asks = todaysAsks()
                away.flatMap { asks[it.daemonId].orEmpty() }.forEach { chooseSmaller(it) }
            }
            Return.REST -> {
                questDao.getMajorsForDaemon(daemonId).filter { it.isActive }
                    .forEach { setPactResting(it.id, resting = true) }
                dialogueDao.comeNear(daemonId, today, lightOn = null)
            }
        }
        if (gone >= 7) writeChapter(daemonId, "Came back after $gone days")
    }

    // ---- The council (v0.1.0) ----

    fun observeCouncils(): Flow<List<CouncilRecord>> = councilDao.observeLatest()

    /** The Sunday whose council is waiting for the user, if any. */
    fun councilWaiting(held: List<CouncilRecord>, daemons: List<Daemon>): Long? {
        val sunday = Council.openOn(LocalDay.of(clock())) ?: return null
        // It takes two to talk, and a week to talk about.
        val seasoned = daemons.any { LocalDay.of(it.createdAt) <= Council.week(sunday).first }
        return sunday.takeIf { daemons.size >= 2 && seasoned && held.none { it.sunday == sunday } }
    }

    data class CouncilSession(
        val sunday: Long,
        val seats: List<Council.Seat>,
        val meeting: Council.Meeting?,
        /** Everyone who may speak, daemons at rest included. */
        val daemons: Map<Long, Daemon>,
    )

    suspend fun openCouncil(sunday: Long): CouncilSession {
        val week = Council.week(sunday)
        val acts = actLogDao.between(week.first, week.last).groupBy { it.daemonId }
        val everyone = daemonDao.getAll()
        val (resting, active) = everyone
            .map { d -> d to Council.Seat(d.id, d.name, VoicePreset.fromKey(d.voicePreset), acts[d.id].orEmpty()) }
            .partition { it.first.retiredAt != null }
        val seats = active.map { it.second }
        val heard = dialogueDao.allLineSeen().filter { it.lineId.startsWith("scene:") }
            .groupBy { it.lineId }.mapValues { (_, rows) -> rows.maxOf { it.playCount } }
        return CouncilSession(
            sunday, seats, Council.meet(seats, resting.map { it.second }, sunday, heard), everyone.associateBy { it.id },
        )
    }

    /**
     * [leaderId] leads until the next council; null skips this one. The
     * conversation counts as [heard] only now, so leaving midway and
     * coming back finds the same one.
     */
    suspend fun concludeCouncil(sunday: Long, leaderId: Long?, heard: Council.Meeting? = null) = transactor.run {
        heard?.let { dialogueStateStore.markSeen(it.left.daemonId, it.sceneId) }
        councilDao.insert(CouncilRecord(sunday, heldOn = LocalDay.of(clock()), leaderId = leaderId))
        if (leaderId != null) writeChapter(
            leaderId, "Led the week of ${LocalDay.date(sunday + 1).format(CHAPTER_DAY)}",
        )
    }

    // ---- Thanks and rest (v0.1.0) ----

    fun observeRetired(): Flow<List<Daemon>> = daemonDao.observeRetired()

    /** Its work is done: it leaves the day but keeps everything it holds. */
    suspend fun layToRest(daemonId: Long) = transactor.run {
        val daemon = daemonDao.getById(daemonId)?.takeIf { it.retiredAt == null } ?: return@run
        daemonDao.update(daemon.copy(retiredAt = clock()))
        writeChapter(daemonId, "Laid to rest, with thanks")
    }

    suspend fun callBack(daemonId: Long) = transactor.run {
        val daemon = daemonDao.getById(daemonId)?.takeIf { it.retiredAt != null } ?: return@run
        daemonDao.update(daemon.copy(retiredAt = null))
        val today = LocalDay.of(clock())
        dialogueStateStore.ensureDaemonState(daemonId)
        dialogueDao.recordVisit(daemonId, today, awaySince = null)
        dialogueDao.comeNear(daemonId, today, lightOn = null)
        writeChapter(daemonId, "Called back")
    }

    // ---- Epic chapters ----

    fun observeEpicChapters(daemonId: Long): Flow<List<EpicChapter>> =
        epicChapterDao.observeForDaemon(daemonId)

    /** Scripture writes its own headings; the words under them are the user's. */
    private suspend fun writeChapter(daemonId: Long, heading: String): Long = epicChapterDao.insert(
        EpicChapter(
            daemonId = daemonId,
            position = epicChapterDao.countForDaemon(daemonId),
            text = "",
            createdAt = clock(),
            heading = heading,
        )
    )

    suspend fun writeWords(chapterId: Long, text: String) = epicChapterDao.updateText(chapterId, text.trim())

    suspend fun deleteEpicChapter(chapterId: Long) = epicChapterDao.deleteById(chapterId)

    /**
     * Authoring shape for the summoning ritual's first batch of minors.
     * Mirrors the v0.0.12 cadence richness on [MinorQuest] so the UI
     * can pass everything in one list instead of N parallel arrays.
     */
    data class NewMinorSpec(
        val title: String,
        val cadence: String = MinorQuest.CADENCE_ONE_OFF,
        val cadenceCount: Int = 1,
        val cadenceDays: Set<Int> = emptySet(),
        val weight: Int = 1,
        val templateId: String? = null,
    )

    /**
     * Authoring shape for one major + its minors. v0.0.14: a daemon can
     * be summoned with several majors at once (each picked from the
     * library or hand-written), so summoning takes a list of these.
     */
    data class NewMajorSpec(
        val title: String,
        val templateId: String? = null,
        val minors: List<NewMinorSpec> = emptyList(),
        val ripenDays: Int = MajorQuest.DEFAULT_RIPEN_DAYS,
    )

    suspend fun summonDaemon(
        name: String,
        archetype: String,
        voicePreset: VoicePreset,
        boonText: String,
        majors: List<NewMajorSpec>,
        theme: String? = null,
        face: String? = null,
    ): Long = transactor.run {
        val daemonId = daemonDao.insert(
            Daemon(
                name = name,
                archetype = archetype,
                voicePreset = voicePreset.name,
                theme = theme,
                face = face,
                createdAt = clock(),
            )
        )
        val boonId = boonDao.insert(
            Boon(daemonId = daemonId, text = boonText, count = 0)
        )
        majors.forEach { majorSpec ->
            insertMajorWithMinors(daemonId, boonId, majorSpec)
        }
        // The day you met is the first visit.
        dialogueStateStore.ensureDaemonState(daemonId)
        dialogueDao.recordVisit(daemonId, LocalDay.of(clock()), awaySince = null)
        daemonId
    }

    /** Shared by summoning and the detail screen's "add from library". */
    private suspend fun insertMajorWithMinors(
        daemonId: Long,
        boonId: Long?,
        majorSpec: NewMajorSpec,
    ): Long {
        val majorId = questDao.insertMajor(
            MajorQuest(
                daemonId = daemonId,
                title = majorSpec.title,
                thresholdCount = majorSpec.minors.size.coerceAtLeast(1),
                wishBoonId = boonId,
                wishRewardCount = 1,
                templateId = majorSpec.templateId,
                ripenDays = majorSpec.ripenDays,
                createdAt = clock(),
            )
        )
        majorSpec.minors.forEach { insertMinor(majorId, it) }
        return majorId
    }

    private suspend fun insertMinor(majorId: Long, spec: NewMinorSpec): Long = questDao.insertMinor(
        MinorQuest(
            majorQuestId = majorId,
            title = spec.title,
            cadence = spec.cadence,
            weight = spec.weight.coerceAtLeast(1),
            cadenceCount = spec.cadenceCount.coerceAtLeast(1),
            cadenceDays = MinorQuest.encodeDays(spec.cadenceDays),
            templateId = spec.templateId,
            createdAt = clock(),
        )
    )

    /**
     * Add a major (with its minors) from the quest library to an
     * existing daemon — the detail screen's "Add from library" path.
     * Wires the daemon's first boon as the wish reward, like [addMajor].
     */
    suspend fun addMajorFromCatalog(daemonId: Long, majorSpec: NewMajorSpec): Long = transactor.run {
        // A round that opened with nothing to carry over gives way.
        questDao.getMajorsForDaemon(daemonId)
            .filter { !it.completed && questDao.getMinorsForMajor(it.id).isEmpty() }
            .forEach { questDao.deleteMajorById(it.id) }
        insertMajorWithMinors(daemonId, boonDao.getForDaemon(daemonId).firstOrNull()?.id, majorSpec)
    }

    /**
     * All writes land in one transaction, so a double tap can't credit
     * the act twice and undo always finds a complete record.
     *
     * Returns null when the completion is rejected (already done / wrong
     * day / window cap).
     */
    suspend fun completeMinor(minorId: Long): CompletedAct? = transactor.run {
        val now = clock()
        val today = LocalDay.of(now)
        val minor = questDao.getMinorById(minorId) ?: return@run null
        if (!isMinorOpenNow(minor, now)) return@run null
        val major = questDao.getMajorById(minor.majorQuestId) ?: return@run null
        val daemon = daemonDao.getById(major.daemonId) ?: return@run null

        val isSameWindow = minor.lastCompletedAt?.let { sameWindowAs(minor, it, now) } ?: false
        val nextCountInWindow = if (isSameWindow) minor.completionsThisWindow + 1 else 1
        questDao.updateMinor(
            minor.copy(
                completed = minor.cadence == MinorQuest.CADENCE_ONE_OFF,
                lastCompletedAt = now,
                completionsThisWindow = nextCountInWindow,
                declinedOn = null,
                declinesInRow = 0,
            )
        )
        questDao.addProgress(major.id, minor.weight)

        val state = dialogueStateStore.ensureDaemonState(daemon.id)
        // Acting is an answer to "how do we go on?".
        // One act answers for the whole pantheon.
        if (state.awaySince != null) dialogueDao.allDaemonState().filter { it.awaySince != null }
            .forEach { dialogueDao.comeNear(it.daemonId, today, lightOn = null) }

        val title = minor.titleOn(today)
        val actId = actLogDao.insert(
            ActLog(
                daemonId = daemon.id,
                majorId = major.id,
                minorId = minor.id,
                title = title,
                weight = minor.weight,
                completedAt = now,
                day = today,
                company = minor.companyWorth(),
                previousCompletedAt = minor.lastCompletedAt,
                previousWindowCount = minor.completionsThisWindow,
                previousDeclines = minor.declinesInRow,
            )
        )

        // Rotation advances by day + in-window count (offset per quest)
        // so a repeating minor doesn't read identically each time.
        val voice = VoicePreset.fromKey(daemon.voicePreset)
        val rotation = today + nextCountInWindow +
            (minor.templateId?.hashCode()?.toLong() ?: minor.id)
        // "The long run is done" would be untrue of its small version.
        val fragment = if (minor.isSmallOn(today)) null
            else minor.fragmentOverride ?: QuestCatalog.minorFragment(minor.templateId)
        CompletedAct(
            actId = actId,
            minorId = minor.id,
            daemonId = daemon.id,
            title = title,
            line = QuestCompletion.minorLine(
                voice = voice,
                fragment = fragment,
                rotation = rotation,
                isDaily = minor.cadence == MinorQuest.CADENCE_DAILY,
                isTender = QuestCompletion.isTender(minor.templateId, daemon.theme),
            ),
        )
    }

    /** Take back the latest completion of [minorId]. See [undoAct]. */
    suspend fun undoLatestAct(minorId: Long): Boolean {
        val act = actLogDao.latestForMinor(minorId) ?: return false
        return undoAct(act.id)
    }

    /**
     * Take back one completion, if it was made today and is still the
     * latest of its quest. Acts of different quests can be undone in any
     * order. Everything the act changed goes back.
     * Returns false when there is nothing to undo.
     */
    suspend fun undoAct(actId: Long): Boolean = transactor.run {
        val act = actLogDao.byId(actId) ?: return@run false
        if (act.completedAt < startOfLocalDay(clock(), TimeZone.getDefault())) return@run false
        if (actLogDao.latestForMinor(act.minorId)?.id != act.id) return@run false

        questDao.getMinorById(act.minorId)?.let { minor ->
            questDao.updateMinor(
                minor.copy(
                    completed = false,
                    lastCompletedAt = act.previousCompletedAt,
                    completionsThisWindow = act.previousWindowCount,
                    declinesInRow = act.previousDeclines,
                )
            )
        }
        questDao.addProgress(act.majorId, -act.weight)

        actLogDao.deleteById(act.id)
        true
    }

    // ---- Pacts (v0.0.20) ----

    /** Days of company behind [major], counting what it had before v13. */
    fun companyOf(major: MajorQuest, logged: Int): Int {
        // Slow acts are worth several days, but never more than have passed.
        val daysSoFar = (LocalDay.of(clock()) - LocalDay.of(major.createdAt) + 1).coerceAtLeast(1)
        return major.companyBase + logged.coerceAtMost(daysSoFar.toInt())
    }

    fun isRipe(major: MajorQuest, company: Int, minors: List<MinorQuest>): Boolean =
        company >= major.ripenDays ||
            minors.any { it.id == major.milestoneMinorId && it.completed }

    fun observeCompanyByMajor(daemonId: Long): Flow<Map<Long, Int>> =
        actLogDao.observeCompanyByMajor(daemonId).map { rows -> rows.associate { it.majorId to it.company } }

    /** Local day of the latest act for this daemon. */
    fun observeLastActDay(daemonId: Long): Flow<Long?> = actLogDao.observeLastDay(daemonId)

    /** What an audience looks back on. */
    suspend fun pactRecap(majorId: Long): PactRecap? {
        val major = questDao.getMajorById(majorId) ?: return null
        val acts = actLogDao.forMajor(majorId)
        val company = companyOf(major, actLogDao.companyOfMajor(majorId))
        return PactRecap(
            major = major,
            company = company,
            isRipe = isRipe(major, company, questDao.getMinorsForMajor(majorId)),
            firstDay = acts.minOfOrNull { it.day },
            daysMet = acts.distinctBy { it.day }.size,
            topActs = acts.groupingBy { it.title }.eachCount().entries
                .sortedByDescending { it.value }.take(3).map { it.key },
        )
    }

    /**
     * Close a pact. In one transaction it: marks it closed, pays a wish
     * if it was ripe, and opens the next round with every
     * act that isn't finished. Opening it here rather than after the user
     * answers "what now?" means that leaving the audience early, or the
     * app dying, never makes living habits disappear.
     */
    suspend fun closePact(majorId: Long): PactClosed? = transactor.run {
        val major = questDao.getMajorById(majorId) ?: return@run null
        if (major.completed) return@run null
        val daemon = daemonDao.getById(major.daemonId) ?: return@run null
        val now = clock()
        val earned = pactRecap(majorId)?.isRipe == true
        questDao.updateMajor(
            major.copy(completed = true, closedAt = now, closureRewarded = earned, pausedAt = null)
        )

        val state = dialogueStateStore.ensureDaemonState(daemon.id)
        val boons = boonDao.getForDaemon(daemon.id)
        var boonId = (boons.firstOrNull { it.id == major.wishBoonId } ?: boons.firstOrNull())?.id
        // The wish is stored before the user names it, so it can't be lost.
        val unnamed = earned && boonId == null
        if (unnamed) boonId = addBoon(daemon.id, UNNAMED_BOON, 0)
        if (earned) {
            boonDao.incrementCount(boonId!!, 1)
            dialogueDao.incrementMajorsClosed(daemon.id)
        }

        val nextId = questDao.insertMajor(
            MajorQuest(
                daemonId = daemon.id,
                title = major.title,
                thresholdCount = major.thresholdCount,
                ripenDays = major.ripenDays,
                wishBoonId = major.wishBoonId,
                milestoneMinorId = major.milestoneMinorId
                    ?.takeIf { questDao.getMinorById(it)?.completed == false },
                templateId = major.templateId,
                fragmentOverride = major.fragmentOverride,
                createdAt = now,
            )
        )
        questDao.moveUnfinishedMinors(major.id, nextId)

        // Quest-specific line for library majors. Only custom majors
        // draw from the engine, so no line is marked as played unseen.
        val voice = VoicePreset.fromKey(daemon.voicePreset)
        PactClosed(
            daemonId = daemon.id,
            closedId = major.id,
            nextId = nextId,
            voice = voice,
            title = major.title,
            chapterId = writeChapter(daemon.id, "Closed “${major.title}”"),
            boonId = boonId.takeIf { earned },
            boonIsUnnamed = unnamed,
            line = QuestCompletion.majorLine(
                voice,
                major.fragmentOverride ?: QuestCatalog.majorFragment(major.templateId),
                state.majorsClosedTotal.toLong() + (major.templateId?.hashCode()?.toLong() ?: 0L),
                isTender = QuestCompletion.isTender(major.templateId, daemon.theme),
            ) ?: pickInline(daemon.id, LineCategory.APOTHEOSIS) ?: voice.apotheosis(daemon.id),
        )
    }

    /** The wish just earned goes to another boon instead. */
    suspend fun moveWish(fromBoonId: Long, toBoonId: Long): Boolean = transactor.run {
        if (fromBoonId == toBoonId || boonDao.getById(toBoonId) == null) return@run false
        if (boonDao.decrementIfAvailable(fromBoonId) == 0) return@run false
        boonDao.incrementCount(toBoonId, 1)
        true
    }

    /** The daemon stays, asking nothing; its acts wait to be called back. */
    suspend fun restAfter(nextId: Long) = transactor.run {
        if (questDao.getMinorsForMajor(nextId).isEmpty()) questDao.deleteMajorById(nextId)
        else setPactResting(nextId, resting = true)
    }

    /**
     * Shape the next round: a longer or shorter run, fewer or more acts,
     * or ([title] given) a different pact altogether. Acts not in
     * [keepActIds] are dropped from it.
     */
    suspend fun reshapePact(
        nextId: Long,
        ripenDays: Int,
        keepActIds: Set<Long>,
        added: List<NewMinorSpec>,
        title: String? = null,
        templateId: String? = null,
    ) = transactor.run {
        val major = questDao.getMajorById(nextId) ?: return@run
        questDao.updateMajor(
            major.copy(
                ripenDays = ripenDays,
                title = title ?: major.title,
                templateId = if (title == null) major.templateId else templateId,
                fragmentOverride = if (title == null) major.fragmentOverride else null,
            )
        )
        questDao.getMinorsForMajor(nextId).filter { it.id !in keepActIds }
            .forEach { questDao.deleteMinorById(it.id) }
        added.forEach { insertMinor(nextId, it) }
    }

    /** Let one pact rest without closing it, or call it back. */
    suspend fun setPactResting(majorId: Long, resting: Boolean) = transactor.run {
        questDao.getMajorById(majorId)?.let {
            questDao.updateMajor(it.copy(pausedAt = if (resting) clock() else null))
            if (!resting) dialogueDao.markNear(it.daemonId, LocalDay.of(clock()))
        }
        Unit
    }

    // ---- Claiming boons (v0.0.20) ----

    fun observeClaims(daemonId: Long): Flow<List<BoonClaim>> = boonClaimDao.observeForDaemon(daemonId)

    /** Spend a wish on [boonId]. Null if none was left. */
    suspend fun claimBoon(boonId: Long): BoonClaim? = transactor.run {
        val boon = boonDao.spend(boonId) ?: return@run null
        dialogueStateStore.ensureDaemonState(boon.daemonId)
        dialogueDao.incrementWishesSpent(boon.daemonId)
        val today = LocalDay.of(clock())
        val claim = BoonClaim(daemonId = boon.daemonId, text = boon.text, day = today, askFrom = today + 1)
        claim.copy(id = boonClaimDao.insert(claim))
    }

    /** How it was. "Not yet" is asked about once more, three days on. */
    suspend fun answerClaim(claimId: Long, answer: String) = transactor.run {
        val claim = boonClaimDao.byId(claimId) ?: return@run
        val askAgain = answer == BoonClaim.NOT_YET && claim.answer != BoonClaim.NOT_YET
        boonClaimDao.answer(claimId, answer, if (askAgain) LocalDay.of(clock()) + 3 else null)
    }

    // ---- CRUD: quests ----

    suspend fun addMajor(
        daemonId: Long,
        title: String,
        ripenDays: Int = MajorQuest.DEFAULT_RIPEN_DAYS,
    ): Long = questDao.insertMajor(
        MajorQuest(
            daemonId = daemonId,
            title = title,
            thresholdCount = 1,
            ripenDays = ripenDays,
            wishBoonId = boonDao.getForDaemon(daemonId).firstOrNull()?.id,
            createdAt = clock(),
        )
    )

    /**
     * Add a minor under the given major. Returns false if the major is
     * already completed (UI should guard this too — see the Architect's
     * loop-hole note in the v0.0.3 design doc).
     */
    suspend fun addMinor(
        majorId: Long,
        title: String,
        cadence: String,
        weight: Int = 1,
        cadenceCount: Int = 1,
        cadenceDays: Set<Int> = emptySet(),
        templateId: String? = null,
    ): Boolean {
        val major = questDao.getMajorById(majorId) ?: return false
        if (major.completed) return false
        questDao.insertMinor(
            MinorQuest(
                majorQuestId = majorId,
                title = title,
                cadence = cadence,
                weight = weight.coerceAtLeast(1),
                cadenceCount = cadenceCount.coerceAtLeast(1),
                cadenceDays = MinorQuest.encodeDays(cadenceDays),
                templateId = templateId,
            )
        )
        return true
    }

    /**
     * Save what the edit form can change about a pact. The rest is read
     * back from the database: acts may have been completed meanwhile.
     */
    suspend fun savePact(edited: MajorQuest) = transactor.run {
        questDao.getMajorById(edited.id)?.let { now ->
            questDao.updateMajor(
                now.copy(
                    title = edited.title,
                    ripenDays = edited.ripenDays.coerceAtLeast(1),
                    milestoneMinorId = edited.milestoneMinorId,
                    // The library's closing words described the old pact.
                    templateId = now.templateId.takeIf { edited.title == now.title },
                    fragmentOverride = now.fragmentOverride.takeIf { edited.title == now.title },
                )
            )
        }
        Unit
    }

    /** Same for one act. */
    suspend fun saveAct(edited: MinorQuest) = transactor.run {
        questDao.getMinorById(edited.id)?.let { now ->
            questDao.updateMinor(
                now.copy(
                    title = edited.title,
                    cadence = edited.cadence,
                    cadenceCount = edited.cadenceCount.coerceAtLeast(1),
                    cadenceDays = edited.cadenceDays,
                    smallerTitle = edited.smallerTitle,
                    templateId = edited.templateId,
                    fragmentOverride = edited.fragmentOverride,
                    // A one-off done long ago would vanish if it became one again.
                    completed = now.completed && edited.cadence == MinorQuest.CADENCE_ONE_OFF,
                )
            )
        }
        Unit
    }

    // ---- Destructive deletes with undo snapshots ----
    //
    // Each delete returns a snapshot the caller can hand back to the
    // matching restore while an undo affordance is showing. Restores
    // re-insert with the ORIGINAL row ids so child FKs stay valid; the
    // DAO's IGNORE strategy makes them safe no-ops if SQLite reused the
    // id for a newer row in the meantime (rowid = max+1 without
    // AUTOINCREMENT). Attention already earned from deleted minors is
    // intentionally not clawed back — mirrors the no-refund rule for
    // spent wishes.

    suspend fun deleteMajor(majorId: Long): MajorDeletion? {
        val major = questDao.getMajorById(majorId) ?: return null
        val minors = questDao.getMinorsForMajor(majorId)
        questDao.deleteMajorById(majorId)
        return MajorDeletion(major, minors)
    }

    /** @return false if the undo lost the id-reuse race and nothing was restored. */
    suspend fun restoreMajor(deletion: MajorDeletion): Boolean {
        if (daemonDao.getById(deletion.major.daemonId) == null) return false
        if (questDao.restoreMajor(deletion.major) == -1L) return false
        questDao.restoreMinors(deletion.minors)
        return true
    }

    suspend fun deleteMinor(minorId: Long): MinorQuest? {
        val minor = questDao.getMinorById(minorId) ?: return null
        questDao.deleteMinorById(minorId)
        return minor
    }

    /** @return false when the parent major is gone or the id was reused. */
    suspend fun restoreMinor(minor: MinorQuest): Boolean {
        questDao.getMajorById(minor.majorQuestId) ?: return false
        return questDao.restoreMinor(minor) != -1L
    }

    // ---- CRUD: boons ----

    suspend fun addBoon(daemonId: Long, text: String, initialCount: Int): Long =
        boonDao.insert(
            Boon(daemonId = daemonId, text = text, count = initialCount.coerceAtLeast(0))
        )

    suspend fun editBoon(boonId: Long, text: String) {
        val clean = text.trim()
        if (clean.isNotEmpty()) boonDao.updateText(boonId, clean)
    }

    suspend fun deleteBoon(boonId: Long): BoonDeletion? {
        val boon = boonDao.getById(boonId) ?: return null
        // The FK is SET_NULL: capture which majors point at this boon
        // BEFORE the delete wipes their `wishBoonId`.
        val grantingMajorIds = questDao.majorIdsGrantingBoon(boonId)
        boonDao.deleteById(boonId)
        return BoonDeletion(boon, grantingMajorIds)
    }

    /** @return false when the daemon is gone or the boon's id was reused. */
    suspend fun restoreBoon(deletion: BoonDeletion): Boolean {
        if (daemonDao.getById(deletion.boon.daemonId) == null) return false
        if (boonDao.restore(deletion.boon) == -1L) return false
        if (deletion.grantingMajorIds.isNotEmpty()) {
            questDao.relinkWishBoon(deletion.grantingMajorIds, deletion.boon.id)
        }
        return true
    }

    // ---- Backup / restore / reset ----

    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    suspend fun exportToJson(appVersion: String): String {
        val daemons = daemonDao.getAll().map { d ->
            val boons = boonDao.getForDaemon(d.id)
            val majors = questDao.getMajorsForDaemon(d.id).map { m ->
                MajorBackup(major = m, minors = questDao.getMinorsForMajor(m.id))
            }
            DaemonBackup(daemon = d, boons = boons, majorQuests = majors)
        }
        // v2 (Skeptic round 4): dialogue state travels with the daemons
        // so restore preserves voice continuity. "The play log IS the
        // relationship."
        // v3 (v0.0.10): epic chapters added; DaemonState gains the
        // attention columns automatically via @Serializable.
        val lineSeen = dialogueDao.allLineSeen()
        val cooldowns = dialogueDao.allCooldowns()
        val states = dialogueDao.allDaemonState()
        val chapters = epicChapterDao.all()
        // v4: personal dates + birthday travel with the backup.
        val personalDates = personalDateDao.getAll()
        val birthday = userPrefs.getBirthdayMonthDay()
        return json.encodeToString(
            PantheonBackup(
                exportedAt = clock(),
                appVersion = appVersion,
                daemons = daemons,
                lineSeen = lineSeen,
                cooldownPlay = cooldowns,
                daemonState = states,
                epicChapters = chapters,
                personalDates = personalDates,
                userBirthdayMonthDay = birthday,
                actLog = actLogDao.all(),
                boonClaims = boonClaimDao.all(),
                councils = councilDao.all(),
            )
        )
    }

    /** Read a backup without touching anything, to show what it holds. */
    fun inspectBackup(jsonText: String): BackupCheck {
        val backup = try {
            json.decodeFromString<PantheonBackup>(jsonText).let {
                if (it.formatVersion < 7) it.withBondsFromLevels(json.parseToJsonElement(jsonText)) else it
            }
        } catch (e: IllegalArgumentException) { // includes SerializationException
            return BackupCheck.Unreadable("This file isn't a Personae backup, or it is damaged.")
        }
        if (backup.formatVersion !in
            PantheonBackup.MIN_SUPPORTED_FORMAT_VERSION..PantheonBackup.CURRENT_FORMAT_VERSION
        ) {
            return BackupCheck.Unreadable(
                "This backup uses format v${backup.formatVersion}; this version of Personae " +
                    "reads v${PantheonBackup.MIN_SUPPORTED_FORMAT_VERSION} to " +
                    "v${PantheonBackup.CURRENT_FORMAT_VERSION}."
            )
        }
        return BackupCheck.Readable(backup)
    }

    /**
     * Replace semantics: wipe the current pantheon, then load the
     * backup, in one transaction. If any row is refused (a dangling
     * reference, say) everything rolls back and the current pantheon is
     * untouched.
     *
     * IDs are preserved so `wishBoonId` references survive the
     * round-trip; SQLite's autoincrement sequence updates to `max(id)`
     * so subsequent insertions don't collide.
     */
    suspend fun importFromJson(jsonText: String): ImportResult {
        val backup = when (val check = inspectBackup(jsonText)) {
            is BackupCheck.Unreadable -> return ImportResult.Error(check.message)
            is BackupCheck.Readable -> check.backup
        }
        try {
            transactor.run { replacePantheon(backup) }
        } catch (e: android.database.SQLException) {
            return ImportResult.Error(
                "This backup contradicts itself, so nothing was imported. Your pantheon is unchanged."
            )
        }
        // DataStore isn't covered by the transaction; write it last.
        // Backups before v4 never held dates, so they can't replace them.
        if (backup.formatVersion >= 4) userPrefs.setBirthdayMonthDay(backup.userBirthdayMonthDay)
        return ImportResult.Success(daemonCount = backup.daemons.size)
    }

    private suspend fun replacePantheon(backup: PantheonBackup) {
        daemonDao.deleteAll() // cascades to everything a daemon owns
        councilDao.deleteAll()
        if (backup.formatVersion >= 4) personalDateDao.deleteAll()
        backup.daemons.forEach { dwc ->
            daemonDao.insert(dwc.daemon)
            dwc.boons.forEach { boonDao.insert(it) }
            dwc.majorQuests.forEach { mwm ->
                // Before v5 there was no such flag; a closed major was paid.
                var major = mwm.major
                if (major.completed && backup.formatVersion < 5) major = major.copy(closureRewarded = true)
                if (backup.formatVersion < 6) major = major.copy(
                    companyBase = (12 * major.progressCount / major.thresholdCount.coerceAtLeast(1)).coerceAtMost(12),
                )
                questDao.insertMajor(major)
                mwm.minors.forEach { questDao.insertMinor(it) }
            }
        }
        // v2: dialogue state. v1 backups have empty lists and the
        // daemons start fresh on dialogue (acceptable degradation).
        val haveSpoken = backup.lineSeen.groupBy { it.daemonId }
        dialogueDao.insertAllDaemonState(
            backup.daemonState.map { state ->
                // Before v5 conversations weren't counted. A daemon with
                // any played line has already introduced itself.
                val lines = haveSpoken[state.daemonId]
                // Restoring is a visit: an old file isn't an absence.
                val here = state.copy(lastVisitDay = LocalDay.of(clock()), awaySince = null)
                if (state.conversationsHad > 0 || lines == null) here
                else here.copy(
                    conversationsHad = 1,
                    firstConversationAt = lines.minOf { it.lastPlayedAt },
                    lastConversationAt = lines.maxOf { it.lastPlayedAt },
                )
            }
        )
        dialogueDao.insertAllLineSeen(backup.lineSeen)
        dialogueDao.insertAllCooldowns(backup.cooldownPlay)
        dialogueDao.deleteExpiredCooldowns(clock())
        epicChapterDao.insertAll(backup.epicChapters) // v3
        personalDateDao.insertAll(backup.personalDates) // v4
        // v5; before v6 days and company weren't recorded, and what they
        // were worth is already in the majors' companyBase.
        actLogDao.insertAll(
            if (backup.formatVersion >= 6) backup.actLog
            else backup.actLog.map { it.copy(day = LocalDay.of(it.completedAt), company = 0) }
        )
        boonClaimDao.insertAll(backup.boonClaims) // v6

        councilDao.insertAll(backup.councils) // v7
    }

    suspend fun reset() {
        transactor.run {
            // FK CASCADE deletes everything a daemon owns.
            daemonDao.deleteAll()
            councilDao.deleteAll()
            // Personal dates + birthday are user identity, also wiped on reset.
            personalDateDao.deleteAll()
        }
        userPrefs.setBirthdayMonthDay(null)
    }

    private fun sameLocalDay(a: Long, b: Long): Boolean {
        val tz = TimeZone.getDefault()
        val ca = Calendar.getInstance(tz).apply { timeInMillis = a }
        val cb = Calendar.getInstance(tz).apply { timeInMillis = b }
        return ca.get(Calendar.YEAR) == cb.get(Calendar.YEAR) &&
            ca.get(Calendar.DAY_OF_YEAR) == cb.get(Calendar.DAY_OF_YEAR)
    }

    private fun sameLocalWeek(a: Long, b: Long): Boolean {
        val tz = TimeZone.getDefault()
        val ca = Calendar.getInstance(tz).apply { timeInMillis = a }
        val cb = Calendar.getInstance(tz).apply { timeInMillis = b }
        // WEEK_OF_YEAR rolls at the Calendar's first-day-of-week (locale
        // default). Pair with year-of-week to avoid edge-of-year collisions.
        return ca.getWeekYear() == cb.getWeekYear() &&
            ca.get(Calendar.WEEK_OF_YEAR) == cb.get(Calendar.WEEK_OF_YEAR)
    }

    private fun sameLocalMonth(a: Long, b: Long): Boolean {
        val tz = TimeZone.getDefault()
        val ca = Calendar.getInstance(tz).apply { timeInMillis = a }
        val cb = Calendar.getInstance(tz).apply { timeInMillis = b }
        return ca.get(Calendar.YEAR) == cb.get(Calendar.YEAR) &&
            ca.get(Calendar.MONTH) == cb.get(Calendar.MONTH)
    }

    /**
     * Whether [last] and [now] fall in the same cadence window for the
     * given [minor]. The single source of truth used by [completeMinor]
     * and by the Daily VM's `isOpenNow`, so completion gating and
     * "open" rendering can't drift.
     *
     * WEEKLY with day-pinning uses per-day windows (one completion per
     * selected day); plain WEEKLY uses the local ISO week.
     */
    fun sameWindowAs(minor: MinorQuest, last: Long, now: Long): Boolean = when (minor.cadence) {
        MinorQuest.CADENCE_DAILY -> sameLocalDay(last, now)
        MinorQuest.CADENCE_WEEKLY ->
            if (minor.cadenceDays.isNullOrBlank()) sameLocalWeek(last, now)
            else sameLocalDay(last, now)
        MinorQuest.CADENCE_MONTHLY -> sameLocalMonth(last, now)
        else -> false
    }

    /**
     * Whether the minor can be completed right now: one-offs until done,
     * day-pinned weeklies only on their days, repeatables until the
     * per-window cap. Shared by the Daily VM's open list and by
     * `buildContext`'s `{quest}` candidate pick so the greeting never
     * names a quest the list wouldn't show.
     */
    fun isMinorOpenNow(m: MinorQuest, nowMs: Long): Boolean {
        if (m.cadence == MinorQuest.CADENCE_ONE_OFF) return !m.completed
        if (m.cadence == MinorQuest.CADENCE_WEEKLY) {
            val days = m.parsedCadenceDays()
            if (days.isNotEmpty()) {
                val today = HolidayCalendar.localCalendar(nowMs).get(Calendar.DAY_OF_WEEK)
                if (today !in days) return false
            }
        }
        val last = m.lastCompletedAt ?: return true
        return if (!sameWindowAs(m, last, nowMs)) true
        else m.completionsThisWindow < m.effectiveCount()
    }
}

data class PactRecap(
    val major: MajorQuest,
    val company: Int,
    val isRipe: Boolean,
    val firstDay: Long?,
    /** Distinct days with an act; what "days together" may claim. */
    val daysMet: Int,
    val topActs: List<String>,
)

/** What a successful [PantheonRepository.closePact] tells the audience. */
data class PactClosed(
    val daemonId: Long,
    val closedId: Long,
    /** The next round, already open with every unfinished act. */
    val nextId: Long,
    val voice: VoicePreset,
    val title: String,
    /** Its entry in Scripture, waiting for the user's words. */
    val chapterId: Long,
    /** The boon that gained a wish; null if the pact was closed early. */
    val boonId: Long?,
    /** The daemon had no boon, so one was made for the user to name. */
    val boonIsUnnamed: Boolean,
    val line: String,
)

/** What a successful [PantheonRepository.completeMinor] tells the UI. */
data class CompletedAct(
    /** Row in `act_log`; hand it to [PantheonRepository.undoAct]. */
    val actId: Long,
    val minorId: Long,
    val daemonId: Long,
    val title: String,
    /** The daemon's voiced reply. */
    val line: String,
)

private const val DAY_MILLIS = 86_400_000L

/** Days without a visit before a return is worth a word. */
const val AWAY_AFTER_DAYS = 3

/** Holds a wish earned before the user named any boon. */
private const val UNNAMED_BOON = "Something you'd enjoy"

private val CHAPTER_DAY = DateTimeFormatter.ofPattern("d MMMM", Locale.ENGLISH)

/**
 * Snapshot returned by [PantheonRepository.deleteMajor], accepted back by
 * [PantheonRepository.restoreMajor] while an undo affordance is live.
 * Carries original row ids — do not persist across process death.
 */
data class MajorDeletion(
    val major: MajorQuest,
    val minors: List<MinorQuest>,
)

/**
 * Snapshot returned by [PantheonRepository.deleteBoon]. [grantingMajorIds]
 * are the majors whose `wishBoonId` the FK's SET_NULL wiped; restore
 * re-points them at the resurrected boon.
 */
data class BoonDeletion(
    val boon: Boon,
    val grantingMajorIds: List<Long>,
)
