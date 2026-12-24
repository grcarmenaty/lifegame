package com.grcarmenaty.lifegame.domain

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.grcarmenaty.lifegame.BareApplication
import com.grcarmenaty.lifegame.TestPantheon
import com.grcarmenaty.lifegame.TestPantheon.Companion.daily
import com.grcarmenaty.lifegame.TestPantheon.Companion.oneOff
import com.grcarmenaty.lifegame.data.entities.LineSeen
import com.grcarmenaty.lifegame.domain.bond.BondStage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(application = BareApplication::class)
class PantheonRepositoryTest {

    private val p = TestPantheon()
    private val repo = p.repo

    @After fun close() = p.close()

    /** Makes the pact ripe without living through it. */
    private suspend fun ripen(id: Long) = p.db.questDao().getMajorById(id)!!
        .let { p.db.questDao().updateMajor(it.copy(companyBase = it.ripenDays)) }

    private suspend fun closeRipe(id: Long): PactClosed { ripen(id); return repo.closePact(id)!! }

    private fun test(block: suspend () -> Unit) = runBlocking { block() }

    // ---- completing and undoing ----

    @Test fun undo_restores_everything_the_act_changed() = test {
        val id = p.summon(minors = listOf(oneOff("Sign up", weight = 4)))
        val minor = p.minors(id).single()
        val major = p.majors(id).single()

        assertNotNull(repo.completeMinor(minor.id))
        assertEquals(4, p.majors(id).single().progressCount)
        assertEquals(1, p.db.actLogDao().all().size)

        assertTrue(repo.undoLatestAct(minor.id))
        assertEquals(minor, p.minors(id).single())
        assertEquals(major, p.majors(id).single())
        assertTrue(p.db.actLogDao().all().isEmpty())
        assertFalse("nothing left to undo", repo.undoLatestAct(minor.id))
    }

    @Test fun an_old_snackbar_cannot_undo_an_earlier_act() = test {
        val id = p.summon(minors = listOf(PantheonRepository.NewMinorSpec("Water", cadence = "DAILY", cadenceCount = 2)))
        val minor = p.minors(id).single()
        repo.completeMinor(minor.id)
        val second = repo.completeMinor(minor.id)!!
        assertTrue(repo.undoLatestAct(minor.id))
        assertFalse(repo.undoAct(second.actId))
        assertEquals(1, p.minors(id).single().completionsThisWindow)
    }

    @Test fun yesterdays_act_cannot_be_undone() = test {
        val id = p.summon()
        val minor = p.minors(id).single()
        repo.completeMinor(minor.id)
        p.moveTo(1, 9)
        assertFalse(repo.undoLatestAct(minor.id))
    }

    @Test fun simultaneous_taps_credit_a_one_off_once() = test {
        val id = p.summon(minors = listOf(oneOff("Sign up", weight = 3)))
        val minor = p.minors(id).single()
        val results = runBlocking(Dispatchers.Default) {
            List(12) { async { repo.completeMinor(minor.id) } }.awaitAll()
        }
        assertEquals(1, results.count { it != null })
        assertEquals(3, p.majors(id).single().progressCount)
    }

    // ---- closing majors ----

    @Test fun closing_pays_one_wish_and_opens_the_next_round_with_its_habits() = test {
        val id = p.summon(minors = listOf(daily("Walk"), oneOff("Buy boots")))
        val first = p.majors(id).single()
        val walk = p.minors(id).first { it.title == "Walk" }
        repo.completeMinor(walk.id)
        repo.completeMinor(p.minors(id).first { it.title == "Buy boots" }.id)

        val closed = closeRipe(first.id)
        assertEquals(1, p.boon(id).count)
        val next = p.majors(id).single { !it.completed }
        assertEquals(closed.nextId, next.id)
        assertEquals("habits go on, finished milestones stay behind", listOf(walk.id), p.db.questDao().getMinorsForMajor(next.id).map { it.id })
        assertFalse("already done today", repo.isMinorOpenNow(p.db.questDao().getMinorById(walk.id)!!, p.now))
        assertNull("closing twice does nothing", repo.closePact(first.id))
        assertEquals(1, p.boon(id).count)
    }

    @Test fun a_pact_ripens_by_distinct_days_or_by_its_milestone() = test {
        val id = p.summon(minors = listOf(daily("Walk"), daily("Stretch"), oneOff("Run 5k")))
        val pact = p.majors(id).single()
        val (walk, stretch, run) = p.minors(id)
        repeat(6) {
            repo.completeMinor(walk.id); repo.completeMinor(stretch.id)
            p.moveTo(2, 9) // days need not be in a row
        }
        assertEquals("two acts on one day are one day", 6, repo.pactRecap(pact.id)!!.company)
        assertFalse(repo.pactRecap(pact.id)!!.isRipe)
        repo.savePact(pact.copy(ripenDays = 6))
        assertTrue(repo.pactRecap(pact.id)!!.isRipe)
        repo.savePact(pact.copy(ripenDays = 20, milestoneMinorId = run.id))
        assertFalse(repo.pactRecap(pact.id)!!.isRipe)
        repo.completeMinor(run.id)
        assertTrue(repo.pactRecap(pact.id)!!.isRipe)
    }

    @Test fun slow_rhythms_are_worth_more_company() = test {
        val weekly = PantheonRepository.NewMinorSpec("Call mum", cadence = "WEEKLY")
        val id = p.summon(minors = listOf(weekly))
        repeat(4) { repo.completeMinor(p.minors(id).single().id); p.moveTo(7, 9) }
        assertEquals(12, repo.pactRecap(p.majors(id).single().id)!!.company)
    }

    @Test fun what_now_can_reshape_or_rest() = test {
        val id = p.summon(minors = listOf(daily("Walk"), daily("Stretch")))
        val a = repo.closePact(p.majors(id).single().id)!!
        val walk = p.minors(id).first { it.title == "Walk" }
        repo.reshapePact(a.nextId, 20, setOf(walk.id), listOf(daily("Swim")), title = "Get to the sea")
        val next = p.majors(id).single { !it.completed }
        assertEquals("Get to the sea" to 20, next.title to next.ripenDays)
        assertEquals(listOf("Walk", "Swim"), p.db.questDao().getMinorsForMajor(next.id).map { it.title })
        val b = repo.closePact(next.id)!!
        repo.restAfter(b.nextId)
        assertTrue(p.majors(id).none { it.isActive })
        assertEquals("its acts wait", 2, p.db.questDao().getMinorsForMajor(b.nextId).size)
        repo.setPactResting(b.nextId, resting = false)
        assertTrue(p.majors(id).any { it.isActive })
    }

    @Test fun closing_early_pays_nothing() = test {
        val id = p.summon()
        val closed = repo.closePact(p.majors(id).single().id)!!
        assertNull(closed.boonId)
        assertEquals(0, p.boon(id).count)
    }

    @Test fun unfinished_milestones_travel_to_the_next_round() = test {
        val id = p.summon(minors = listOf(oneOff("Buy boots"), oneOff("Run 5k")))
        val (boots, run) = p.minors(id)
        repo.savePact(p.majors(id).single().copy(milestoneMinorId = run.id))
        repo.completeMinor(boots.id)
        val next = closeRipe(p.majors(id).single().id).nextId
        assertEquals(listOf("Run 5k"), p.db.questDao().getMinorsForMajor(next).map { it.title })
        assertEquals(run.id, p.db.questDao().getMajorById(next)!!.milestoneMinorId)
    }

    @Test fun a_wish_waits_when_there_is_no_boon_to_hold_it() = test {
        val id = p.summon()
        repo.deleteBoon(p.boon(id).id)
        val closed = closeRipe(p.majors(id).single().id)
        assertTrue(closed.boonIsUnnamed)
        assertEquals(1, p.boon(id).count)
    }

    @Test fun one_act_cannot_ripen_a_pact_on_its_first_day() = test {
        val id = p.summon(minors = listOf(PantheonRepository.NewMinorSpec("Pay it", cadence = "MONTHLY")))
        repo.completeMinor(p.minors(id).single().id)
        assertEquals(1, repo.pactRecap(p.majors(id).single().id)!!.company)
    }

    @Test fun a_wish_can_move_to_another_boon() = test {
        val id = p.summon()
        val other = repo.addBoon(id, "a new book", 0)
        val closed = closeRipe(p.majors(id).single().id)
        assertTrue(repo.moveWish(closed.boonId!!, other))
        assertEquals(listOf(0, 1), p.db.boonDao().getForDaemon(id).map { it.count })
        assertFalse("only one wish to move", repo.moveWish(closed.boonId!!, other))
    }

    // ---- negotiation ----

    @Test fun smaller_counts_in_full_and_is_remembered() = test {
        val id = p.summon()
        val walk = p.minors(id).single()
        assertFalse("nothing to reuse yet", repo.chooseSmaller(walk.id))
        assertTrue(repo.chooseSmaller(walk.id, " Shoes on "))
        val done = repo.completeMinor(walk.id)!!
        assertEquals("Shoes on", done.title)
        assertEquals(1, repo.pactRecap(p.majors(id).single().id)!!.company)
        p.moveTo(1, 9)
        assertEquals("tomorrow starts full", "Walk", p.minors(id).single().titleOn(LocalDay.of(p.now)))
        assertTrue(repo.chooseSmaller(walk.id))
        assertEquals("Shoes on", p.minors(id).single().titleOn(LocalDay.of(p.now)))
    }

    @Test fun not_today_costs_nothing_and_can_be_taken_back() = test {
        val id = p.summon()
        val walk = p.minors(id).single()
        repeat(2) { repo.decline(walk.id) } // a double tap is one refusal
        assertEquals(1, p.minors(id).single().declinesInRow)
        assertTrue(repo.todaysAsks()[id] == listOf(walk.id))
        assertFalse("no message about something put off", repo.allDaemonsForNudge().single().hasOpenQuest)
        repo.undoDecline(walk.id)
        assertEquals(0, p.minors(id).single().declinesInRow)
        repeat(3) { p.moveTo(1, 9); repo.decline(walk.id) }
        assertEquals(3, p.minors(id).single().declinesInRow)
        p.moveTo(1, 9)
        repo.completeMinor(walk.id)
        assertEquals(0, p.minors(id).single().declinesInRow)
    }

    @Test fun undoing_an_act_restores_the_refusals_before_it() = test {
        val id = p.summon()
        val walk = p.minors(id).single()
        repeat(2) { repo.decline(walk.id); p.moveTo(1, 9) }
        repo.completeMinor(walk.id)
        repo.undoLatestAct(walk.id)
        assertEquals(2, p.minors(id).single().declinesInRow)
    }

    @Test fun a_greeting_stops_naming_what_was_declined_or_made_smaller() = test {
        val id = p.summon(minors = listOf(daily("Water the fern"), daily("Walk")))
        val fern = p.minors(id).first { it.title == "Water the fern" }
        repo.dailyGreeting(id)
        val key = p.state(id).greetingKey!!
        suspend fun plant() = p.db.dialogueDao().saveGreeting(id, "Try “Water the fern”.", key, fern.id, null)
        plant(); repo.decline(fern.id)
        assertFalse("fern" in repo.dailyGreeting(id)!!)
        repo.undoDecline(fern.id); plant(); repo.chooseSmaller(fern.id, "One cup")
        assertFalse("Water the fern" in repo.dailyGreeting(id)!!)
    }

    @Test fun keeping_only_the_small_version_makes_it_the_act() = test {
        val id = p.summon()
        val walk = p.minors(id).single()
        repo.chooseSmaller(walk.id, "Shoes on")
        repo.keepAct(walk.id, asSmaller = "Shoes on")
        val now = p.minors(id).single()
        assertEquals("Shoes on" to null, now.title to now.smallerTitle)
    }

    // ---- boons ----

    @Test fun a_claimed_boon_is_asked_about_and_not_yet_is_asked_once_more() = test {
        val id = p.summon()
        assertNull("no wish, no claim", repo.claimBoon(p.boon(id).id))
        closeRipe(p.majors(id).single().id)
        val claim = repo.claimBoon(p.boon(id).id)!!
        assertEquals(0, p.boon(id).count)
        assertEquals(LocalDay.of(p.now) + 1, claim.askFrom)
        p.moveTo(1, 9)
        repo.answerClaim(claim.id, "NOT_YET")
        assertEquals(LocalDay.of(p.now) + 3, p.db.boonClaimDao().byId(claim.id)!!.askFrom)
        repo.answerClaim(claim.id, "NOT_YET")
        assertNull("then it lets it be", p.db.boonClaimDao().byId(claim.id)!!.askFrom)
    }

    // ---- greeting ----

    @Test fun introduces_itself_once_and_keeps_its_words_within_a_part_of_day() = test {
        val id = p.summon()
        val first = repo.dailyGreeting(id)
        assertEquals(first, repo.dailyGreeting(id))
        assertEquals(1, p.state(id).conversationsHad)

        p.moveTo(0, 14)
        assertNotEquals(first, repo.dailyGreeting(id))
        assertEquals("same day, still one conversation", 1, p.state(id).conversationsHad)

        p.moveTo(1, 9)
        repo.dailyGreeting(id)
        assertEquals(2, p.state(id).conversationsHad)
    }

    @Test fun a_greeting_stops_naming_a_quest_once_it_is_done() = test {
        val id = p.summon(minors = listOf(daily("Water the fern")))
        val minor = p.minors(id).single()
        val key = run { repo.dailyGreeting(id); p.state(id).greetingKey!! }
        p.db.dialogueDao().saveGreeting(id, "Start with “Water the fern”.", key, minor.id, null)
        assertEquals("Start with “Water the fern”.", repo.dailyGreeting(id))
        repo.completeMinor(minor.id)
        assertFalse("Water the fern" in repo.dailyGreeting(id)!!)
    }

    @Test fun a_greeting_stops_naming_a_quest_of_a_closed_major() = test {
        val id = p.summon(minors = listOf(daily("Water the fern")))
        val key = run { repo.dailyGreeting(id); p.state(id).greetingKey!! }
        p.db.dialogueDao().saveGreeting(id, "Start with “Water the fern”.", key, p.minors(id).single().id, null)
        repo.restAfter(repo.closePact(p.majors(id).single().id)!!.nextId)
        assertFalse("Water the fern" in repo.dailyGreeting(id)!!)
    }

    @Test fun a_resting_day_only_interrupts_for_a_moment() = test {
        val id = p.summon()
        assertNotNull("the first meeting is one", repo.dailyGreeting(id, restingDay = true))
        p.moveTo(1, 9)
        assertNull(repo.dailyGreeting(id, restingDay = true))
        assertEquals("nothing was used up", 1, p.db.dialogueDao().lineSeenForDaemon(id).size)
    }

    // ---- backup ----

    @Test fun a_backup_round_trip_keeps_history() = test {
        val id = p.summon()
        repo.completeMinor(p.minors(id).single().id)
        repo.dailyGreeting(id)
        repo.closePact(p.majors(id).single().id)
        repo.writeWords(p.db.epicChapterDao().forDaemon(id).first().id, "We began.")
        repo.concludeCouncil(20_000, id)
        repo.layToRest(id)
        repo.callBack(id)
        repo.claimBoon(p.boon(id).id)
        val before = repo.exportToJson("test")

        repo.reset()
        assertEquals(0, repo.daemonCount())
        assertEquals(ImportResult.Success(1), repo.importFromJson(before))
        assertEquals(before, repo.exportToJson("test"))
    }

    @Test fun a_contradictory_backup_changes_nothing() = test {
        val id = p.summon()
        val good = repo.exportToJson("test")
        val major = p.majors(id).single().id
        val broken = good.replace("\"majorQuestId\": $major", "\"majorQuestId\": 9999")
        assertNotEquals(good, broken)
        assertTrue(repo.importFromJson(broken) is ImportResult.Error)
        assertEquals(good, repo.exportToJson("test"))
    }

    @Test fun garbage_is_refused_before_anything_happens() = test {
        p.summon()
        val good = repo.exportToJson("test")
        assertTrue(repo.importFromJson("{ not json") is ImportResult.Error)
        assertTrue(repo.importFromJson(good.replace("\"formatVersion\": 7", "\"formatVersion\": 99")) is ImportResult.Error)
        assertEquals(good, repo.exportToJson("test"))
    }

    @Test fun a_v4_backup_does_not_replay_the_introduction() = test {
        val id = p.summon()
        p.db.dialogueDao().upsertDaemonState(com.grcarmenaty.lifegame.data.entities.DaemonState(id))
        p.db.dialogueDao().upsertLineSeen(LineSeen(id, "or_first_ever", p.now - 1000, 40))
        repo.closePact(p.majors(id).single().id)
        val v4 = repo.exportToJson("test")
            .replace("\"formatVersion\": 7", "\"formatVersion\": 4")
            .replace("\"closureRewarded\": true", "\"closureRewarded\": false")
        assertEquals(ImportResult.Success(1), repo.importFromJson(v4))
        assertEquals(1, p.state(id).conversationsHad)
        assertTrue(p.majors(id).first { it.completed }.closureRewarded)
    }

    // ---- boons ----

    @Test fun rewording_a_boon_keeps_its_wishes() = test {
        val id = p.summon()
        val boon = p.db.boonDao().getForDaemon(id).single()
        p.db.boonDao().incrementCount(boon.id, 3)
        repo.editBoon(boon.id, "  a whole slow morning ")
        repo.editBoon(boon.id, "   ")
        val after = p.db.boonDao().getForDaemon(id).single()
        assertEquals("a whole slow morning", after.text)
        assertEquals(3, after.count)
    }

    // ---- the bond ----

    private suspend fun live(id: Long, days: Int, act: String = "Walk") {
        val minor = p.minors(id).first { it.title == act }
        repeat(days) { repo.completeMinor(minor.id); p.moveTo(1, 9) }
    }

    private suspend fun stage(id: Long) = repo.observeBond(repo.getDaemon(id)!!).first().stage

    @Test fun growing_closer_takes_days_and_pacts_and_pays_a_wish_once() = test {
        val id = p.summon()
        live(id, 2)
        assertEquals(BondStage.STRANGER, stage(id))
        assertNull(repo.celebrateStage(id))
        live(id, 1)
        assertEquals(BondStage.ACQUAINTANCE, stage(id))
        assertEquals(1, repo.celebrateStage(id)!!.count)
        assertNull("only once", repo.celebrateStage(id))
        live(id, 9)
        assertEquals("twelve days, but no pact yet", BondStage.ACQUAINTANCE, stage(id))
        repo.closePact(p.majors(id).single().id)
        assertEquals(BondStage.CONFIDANT, stage(id))
        assertTrue(p.db.epicChapterDao().forDaemon(id).any { it.heading == "Became acquaintances" })
    }

    @Test fun nothing_takes_closeness_away() = test {
        val id = p.summon()
        live(id, 12)
        repo.closePact(p.majors(id).single().id)
        repo.deleteMajor(p.majors(id).first { it.completed }.id)
        p.moveTo(400, 9)
        repo.noteVisit()
        assertEquals(BondStage.CONFIDANT, stage(id))
    }

    @Test fun a_slow_rhythm_reaches_kin_too() = test {
        val id = p.summon(minors = listOf(PantheonRepository.NewMinorSpec("Walk", cadence = "WEEKLY")))
        var weeks = 0
        while (stage(id) != BondStage.KIN && weeks < 52) {
            repo.completeMinor(p.minors(id).single().id)
            val pact = p.majors(id).single { !it.completed }
            if (repo.pactRecap(pact.id)!!.isRipe) repo.closePact(pact.id)
            p.moveTo(7, 9); weeks++
        }
        assertTrue("took $weeks weeks", weeks in 12..24)
    }

    // ---- coming back ----

    @Test fun a_return_is_noticed_once_and_any_answer_settles_it() = test {
        val a = p.summon(); val b = p.summon(name = "Moss")
        repo.noteVisit()
        p.moveTo(2, 9); repo.noteVisit()
        assertNull("two days is just life", p.state(a).awaySince)
        p.moveTo(9, 9); repo.noteVisit()
        assertEquals(LocalDay.of(p.now) - 9, p.state(a).awaySince)
        assertNotNull(p.state(b).awaySince)
        repo.answerReturn(a, PantheonRepository.Return.PICK_UP)
        assertNull(p.state(a).awaySince); assertNull(p.state(b).awaySince)
        assertTrue(p.db.epicChapterDao().forDaemon(a).any { it.heading == "Came back after 9 days" })
        repo.noteVisit()
        assertNull("not asked twice", p.state(a).awaySince)
    }

    @Test fun leaving_right_after_meeting_is_noticed_too() = test {
        val id = p.summon()
        p.moveTo(8, 9); repo.noteVisit()
        assertNotNull(p.state(id).awaySince)
    }

    @Test fun something_small_means_one_small_act() = test {
        val id = p.summon(minors = List(3) { daily("Act $it") })
        p.minors(id).forEach { repo.chooseSmaller(it.id, "small ${it.title}"); repo.backToFull(it.id) }
        repo.noteVisit(); p.moveTo(5, 9); repo.noteVisit()
        assertEquals(3, repo.todaysAsks().getValue(id).size)
        repo.answerReturn(id, PantheonRepository.Return.SMALLER)
        val ask = repo.todaysAsks().getValue(id).single()
        assertTrue(p.minors(id).first { it.id == ask }.isSmallOn(LocalDay.of(p.now)))
        p.moveTo(1, 9)
        assertEquals("only that day", 3, repo.todaysAsks().getValue(id).size)
    }

    @Test fun letting_it_rest_is_only_about_that_daemon() = test {
        val a = p.summon(); val b = p.summon(name = "Moss")
        repo.noteVisit(); p.moveTo(8, 9); repo.noteVisit()
        repo.answerReturn(a, PantheonRepository.Return.REST)
        assertTrue(p.majors(a).none { it.isActive })
        assertTrue(p.majors(b).all { it.isActive })
        assertNotNull("Moss may still ask", p.state(b).awaySince)
        p.moveTo(8, 9); repo.noteVisit()
        assertNull("a resting daemon doesn't miss anyone", p.state(a).awaySince)
    }

    @Test fun simply_doing_something_is_an_answer() = test {
        val a = p.summon(); val b = p.summon(name = "Moss")
        repo.noteVisit(); p.moveTo(8, 9); repo.noteVisit()
        repo.completeMinor(p.minors(b).single().id)
        assertNull(p.state(a).awaySince); assertNull(p.state(b).awaySince)
    }

    // ---- council and rest ----

    @Test fun the_leader_asks_in_full_until_the_next_sunday() = test {
        val a = p.summon(minors = List(4) { daily("A$it") })
        val b = p.summon(name = "Moss", minors = List(4) { daily("B$it") })
        p.moveTo(6, 20) // Monday 12 January + 6 = Sunday 18
        val sunday = LocalDay.of(p.now)
        assertEquals(sunday, repo.councilWaiting(emptyList(), listOf(repo.getDaemon(a)!!, repo.getDaemon(b)!!)))
        repo.concludeCouncil(sunday, b)
        fun sizes(m: Map<Long, List<Long>>) = m[a]!!.size to m[b]!!.size
        assertNotEquals("not yet on Sunday itself", 1 to 3, sizes(repo.todaysAsks()))
        repeat(7) { p.moveTo(1, 9); assertEquals(1 to 3, sizes(repo.todaysAsks())) }
        p.moveTo(1, 9)
        assertNotEquals(1 to 3, sizes(repo.todaysAsks()))
        assertNull(repo.councilWaiting(p.db.councilDao().latest(), emptyList()))
    }

    @Test fun a_daemon_at_rest_asks_for_nothing_and_can_come_back() = test {
        val id = p.summon()
        repo.layToRest(id)
        assertTrue(repo.todaysAsks().isEmpty())
        assertTrue(repo.allDaemonsForNudge().isEmpty())
        assertEquals(1, p.majors(id).size)
        p.moveTo(40, 9)
        repo.callBack(id); repo.noteVisit()
        assertNull("being called isn't coming back", p.state(id).awaySince)
        assertEquals(1, repo.todaysAsks().getValue(id).size)
    }

    // ---- old backups ----

    @Test fun old_levels_become_the_same_numbered_stage() = test {
        val id = p.summon()
        repo.dailyGreeting(id)
        val old = repo.exportToJson("test")
            .replace("\"formatVersion\": 7", "\"formatVersion\": 6")
            // Decayed to level 1, but level 3 was once reached.
            .replace("\"stageSeen\": 0", "\"attentionPoints\": 20, \"lastSeenLevel\": 3")
        assertEquals(ImportResult.Success(1), repo.importFromJson(old))
        assertEquals(BondStage.COMPANION, stage(id))
        assertNull("nothing new to celebrate", repo.celebrateStage(id))
        repo.noteVisit()
        assertNull("restoring is a visit", p.state(id).awaySince)
    }

    @Test fun days_in_the_log_are_not_counted_twice() = test {
        val id = p.summon()
        live(id, 5)
        val old = repo.exportToJson("test")
            .replace("\"formatVersion\": 7", "\"formatVersion\": 6")
            .replace("\"stageSeen\": 0", "\"attentionPoints\": 12, \"lastSeenLevel\": 1")
        repo.importFromJson(old)
        assertEquals(5, repo.observeBond(repo.getDaemon(id)!!).first().days)
    }

    @Test fun memories_claim_only_what_the_log_can_show() = test {
        val id = p.summon(voice = VoicePreset.HERMIT)
        repo.closePact(p.majors(id).single().id) // on day one: not seen through
        p.db.dialogueDao().upsertDaemonState(p.state(id).copy(bondDaysBase = 12, pactsBase = 1, stageSeen = 2))
        repo.completeMinor(p.minors(id).single().id)
        repeat(60) { p.moveTo(1, 9); repo.noteVisit(); repo.dailyGreeting(id) }
        val told = p.db.dialogueDao().lineSeenForDaemon(id).map { it.lineId }.filter { it.startsWith("memory:") }
        assertTrue("remembers something: $told", told.any { "recallDays" in it })
        assertTrue("but not a first act or a finished pact: $told", told.none { "recallFirst" in it || "recallPact" in it })
    }

    @Test fun calling_back_twice_writes_once() = test {
        val id = p.summon()
        repeat(2) { repo.layToRest(id) }
        repeat(2) { repo.callBack(id) }
        assertEquals(2, p.db.epicChapterDao().forDaemon(id).size)
    }
}
