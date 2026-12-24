package com.grcarmenaty.lifegame.domain

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.grcarmenaty.lifegame.BareApplication
import com.grcarmenaty.lifegame.TestPantheon
import com.grcarmenaty.lifegame.TestPantheon.Companion.daily
import com.grcarmenaty.lifegame.TestPantheon.Companion.oneOff
import com.grcarmenaty.lifegame.data.entities.LineSeen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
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

    private fun test(block: suspend () -> Unit) = runBlocking { block() }

    // ---- completing and undoing ----

    @Test fun undo_restores_everything_the_act_changed() = test {
        val id = p.summon(minors = listOf(oneOff("Sign up", weight = 4)))
        val minor = p.minors(id).single()
        val major = p.majors(id).single()
        val state = p.db.dialogueDao().daemonState(id)

        assertNotNull(repo.completeMinor(minor.id))
        assertEquals(4, p.majors(id).single().progressCount)
        assertEquals(1, p.db.actLogDao().all().size)

        assertTrue(repo.undoLatestAct(minor.id))
        assertEquals(minor, p.minors(id).single())
        assertEquals(major, p.majors(id).single())
        assertEquals(0, p.state(id).attentionPoints)
        assertEquals(state?.minorsCompletedSinceAccrual ?: 0, p.state(id).minorsCompletedSinceAccrual)
        assertTrue(p.db.actLogDao().all().isEmpty())
        assertFalse("nothing left to undo", repo.undoLatestAct(minor.id))
    }

    @Test fun undo_takes_back_the_wish_the_act_earned() = test {
        // Oracle grants a wish every 4 acts.
        val id = p.summon(minors = List(4) { daily("Act $it") })
        val minors = p.minors(id)
        minors.dropLast(1).forEach { assertNull(repo.completeMinor(it.id)!!.wishEarned) }
        assertEquals("a slow coffee", repo.completeMinor(minors.last().id)!!.wishEarned)
        assertEquals(1, p.db.boonDao().getForDaemon(id).single().count)

        repo.undoLatestAct(minors.last().id)
        assertEquals(0, p.db.boonDao().getForDaemon(id).single().count)
        assertEquals(3, p.state(id).minorsCompletedSinceAccrual)
        // Doing it again earns it again, once.
        assertNotNull(repo.completeMinor(minors.last().id)!!.wishEarned)
        assertEquals(1, p.db.boonDao().getForDaemon(id).single().count)
    }

    @Test fun undoing_after_the_wish_was_spent_does_not_go_negative() = test {
        val id = p.summon(minors = List(4) { daily("Act $it") })
        val minors = p.minors(id)
        minors.forEach { repo.completeMinor(it.id) }
        repo.spendBoon(p.db.boonDao().getForDaemon(id).single().id)
        assertTrue(repo.undoLatestAct(minors.last().id))
        assertEquals(0, p.db.boonDao().getForDaemon(id).single().count)
    }

    @Test fun undoing_in_any_order_ends_at_zero() = test {
        val id = p.summon(minors = List(5) { daily("Act $it") })
        val minors = p.minors(id)
        for (order in listOf(minors, minors.reversed(), minors.shuffled(kotlin.random.Random(3)))) {
            minors.forEach { repo.completeMinor(it.id) }
            assertEquals(1, p.db.boonDao().getForDaemon(id).single().count)
            assertEquals(1, p.state(id).minorsCompletedSinceAccrual)
            order.forEach { assertTrue(repo.undoLatestAct(it.id)) }
            assertEquals(0, p.db.boonDao().getForDaemon(id).single().count)
            assertEquals(0, p.state(id).minorsCompletedSinceAccrual)
            assertEquals(0, p.state(id).attentionPoints)
        }
    }

    @Test fun redoing_the_act_that_earned_a_wish_changes_nothing() = test {
        val id = p.summon(minors = List(5) { daily("Act $it") })
        val minors = p.minors(id)
        minors.forEach { repo.completeMinor(it.id) }
        repo.undoLatestAct(minors[3].id)
        repo.completeMinor(minors[3].id)
        assertEquals(1, p.db.boonDao().getForDaemon(id).single().count)
        assertEquals(1, p.state(id).minorsCompletedSinceAccrual)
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
        assertEquals(3, p.state(id).attentionPoints)
        assertEquals(3, p.majors(id).single().progressCount)
    }

    // ---- closing majors ----

    @Test fun closing_again_after_a_reopen_pays_nothing() = test {
        val id = p.summon()
        val major = p.majors(id).single()
        repeat(5) {
            assertNotNull(repo.completeMajor(major.id))
            repo.reopenMajor(major.id)
        }
        assertEquals(25, p.state(id).attentionPoints)
        assertEquals(1, p.state(id).majorsClosedTotal)
    }

    @Test fun only_the_first_closure_is_called_the_first() = test {
        val id = p.summon()
        repo.addMajor(id, "Second")
        repo.addMajor(id, "Third")
        val played = mutableListOf<Set<String>>()
        p.majors(id).forEach {
            repo.completeMajor(it.id)
            played += p.db.dialogueDao().lineSeenForDaemon(id).map { l -> l.lineId }.toSet()
        }
        assertTrue("or_apotheosis_first_ever" in played[0])
        val counts = p.db.dialogueDao().lineSeenForDaemon(id).associate { it.lineId to it.playCount }
        assertEquals(1, counts["or_apotheosis_first_ever"])
        assertEquals(3, counts.filterKeys { "apotheosis" in it }.size)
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
        repo.completeMajor(p.majors(id).single().id)
        assertFalse("Water the fern" in repo.dailyGreeting(id)!!)
    }

    @Test fun a_resting_day_only_interrupts_for_a_moment() = test {
        val id = p.summon()
        assertNotNull("the first meeting is one", repo.dailyGreeting(id, restingDay = true))
        p.moveTo(1, 9)
        assertNull(repo.dailyGreeting(id, restingDay = true))
        assertEquals("nothing was used up", 1, p.db.dialogueDao().lineSeenForDaemon(id).size)
    }

    @Test fun decaying_to_a_level_is_not_celebrated() = test {
        val id = p.summon(voice = VoicePreset.CHEERLEADER)
        repo.dailyGreeting(id)
        p.db.dialogueDao().addAttention(id, 36, p.now) // straight past level 1
        p.moveTo(1, 9)
        repo.dailyGreeting(id)
        assertTrue("ch_level_2_reached" in p.db.dialogueDao().lineSeenForDaemon(id).map { it.lineId })
        p.db.dialogueDao().removeAttention(id, 10)
        repeat(6) { p.moveTo(1, 9); repo.dailyGreeting(id) }
        assertFalse("ch_level_1_reached" in p.db.dialogueDao().lineSeenForDaemon(id).map { it.lineId })
    }

    // ---- decay ----

    @Test fun time_spent_paused_is_never_charged() = test {
        val id = p.summon(voice = VoicePreset.DRILL_SERGEANT)
        repo.dailyGreeting(id) // creates the state row
        p.db.dialogueDao().addAttention(id, 160, p.now)
        repo.setNotificationsEnabled(id, false)
        p.moveTo(30, 9)
        repo.runDecay()
        repo.setNotificationsEnabled(id, true)
        repo.runDecay()
        assertEquals(160, p.state(id).attentionPoints)
        p.moveTo(3, 9)
        repo.runDecay()
        assertTrue("and it resumes from there", p.state(id).attentionPoints in 145..159)
    }

    // ---- lapses ----

    @Test fun a_full_yesterday_is_not_a_lapse() = test {
        val id = p.summon(voice = VoicePreset.STOIC)
        val minor = p.minors(id).single()
        repeat(6) {
            repo.completeMinor(minor.id)
            p.moveTo(1, 9)
            repo.dailyGreeting(id)
            repo.pickNudgeLine(id)
        }
        val seen = p.db.dialogueDao().lineSeenForDaemon(id).map { it.lineId }
        assertTrue("lapse lines after perfect days: $seen", seen.none { "lapse" in it })
    }

    @Test fun habits_of_a_closed_major_cannot_lapse() = test {
        val id = p.summon(voice = VoicePreset.STOIC)
        repo.completeMinor(p.minors(id).single().id)
        repo.completeMajor(p.majors(id).single().id)
        assertEquals(0, p.db.questDao().countDailyMinorsLapsed(id, p.now + 10 * 86_400_000L))
    }

    // ---- backup ----

    @Test fun a_backup_round_trip_keeps_history() = test {
        val id = p.summon()
        repo.completeMinor(p.minors(id).single().id)
        repo.dailyGreeting(id)
        repo.completeMajor(p.majors(id).single().id)
        repo.addEpicChapter(id, "We began.")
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
        assertTrue(repo.importFromJson(good.replace("\"formatVersion\": 5", "\"formatVersion\": 99")) is ImportResult.Error)
        assertEquals(good, repo.exportToJson("test"))
    }

    @Test fun a_v4_backup_does_not_replay_the_introduction() = test {
        val id = p.summon()
        p.db.dialogueDao().upsertDaemonState(com.grcarmenaty.lifegame.data.entities.DaemonState(id))
        p.db.dialogueDao().upsertLineSeen(LineSeen(id, "or_first_ever", p.now - 1000, 40))
        repo.completeMajor(p.majors(id).single().id)
        val v4 = repo.exportToJson("test")
            .replace("\"formatVersion\": 5", "\"formatVersion\": 4")
            .replace("\"closureRewarded\": true", "\"closureRewarded\": false")
        assertEquals(ImportResult.Success(1), repo.importFromJson(v4))
        assertEquals(1, p.state(id).conversationsHad)
        assertTrue(p.majors(id).single().closureRewarded)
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
}
