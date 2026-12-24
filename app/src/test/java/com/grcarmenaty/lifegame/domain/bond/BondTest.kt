package com.grcarmenaty.lifegame.domain.bond

import com.grcarmenaty.lifegame.data.entities.ActLog
import com.grcarmenaty.lifegame.data.entities.BoonClaim
import com.grcarmenaty.lifegame.data.entities.MajorQuest
import com.grcarmenaty.lifegame.domain.Council
import com.grcarmenaty.lifegame.domain.LocalDay
import com.grcarmenaty.lifegame.domain.VoicePreset
import com.grcarmenaty.lifegame.domain.dialogue.Scenes
import com.grcarmenaty.lifegame.domain.dialogue.Scenes.Situation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BondTest {

    @Test fun both_measures_are_needed() {
        assertEquals(BondStage.STRANGER, Bond(2, 9).stage)
        assertEquals(BondStage.ACQUAINTANCE, Bond(80, 0).stage)
        assertEquals(BondStage.COMPANION, Bond(80, 3).stage)
        assertEquals(BondStage.KIN, Bond(60, 4).stage)
    }

    @Test fun the_next_step_is_said_in_words() {
        assertEquals("1 more day of company", Bond(2, 0).untilNext())
        assertEquals("1 more pact seen through", Bond(12, 0).untilNext())
        assertEquals("15 more days of company and 2 more pacts seen through", Bond(45, 2).untilNext())
        assertNull(Bond(60, 4).untilNext())
    }

    @Test fun when_reads_like_speech() {
        fun say(from: String, to: String) = Memories.describe(LocalDate.parse(from).toEpochDay(), LocalDate.parse(to).toEpochDay())
        assertEquals("on Tuesday", say("2026-03-10", "2026-03-14"))
        assertEquals("eleven days ago", say("2026-03-10", "2026-03-21"))
        assertEquals("three weeks ago", say("2026-03-01", "2026-03-23"))
        assertEquals("last month", say("2026-02-01", "2026-03-05"))
        assertEquals("in January", say("2026-01-05", "2026-03-05"))
        assertEquals("in November last year", say("2025-11-05", "2026-01-20"))
        assertEquals("in May 2024", say("2024-05-05", "2026-01-20"))
    }

    private val today = LocalDate.parse("2026-06-01").toEpochDay()
    private fun act(day: Long, title: String = "Easy jog") =
        ActLog(daemonId = 1, majorId = 1, minorId = 1, title = title, weight = 1, completedAt = 0, day = day)
    private fun facts(stage: BondStage, own: String? = null) = Memories.Facts(
        daemonId = 1, voice = VoicePreset.HERMIT, stage = stage, today = today, metOn = today - 90,
        firstAct = act(today - 90, "Tie the shoes"), recentActs = listOf(act(today - 11), act(today)),
        closedPacts = listOf(MajorQuest(id = 1, daemonId = 1, title = "Run a 10k", thresholdCount = 1, completed = true, closedAt = LocalDay.startMillis(today - 20), createdAt = 0)),
        claims = listOf(BoonClaim(daemonId = 1, text = "A slow bath", day = today - 9, askFrom = null, answer = BoonClaim.GOOD)),
        others = listOf("Sibyl"), ownLine = own,
    )

    /** Everything a daemon would tell, in the order it would tell it. */
    private fun told(f: Memories.Facts, times: Int): List<Memories.Memory> {
        val played = mutableMapOf<String, Int>()
        return List(times) { Memories.pick(f, played)!!.also { played.merge(it.id, 1, Int::plus) } }
    }

    @Test fun strangers_remember_nothing() = assertNull(Memories.pick(facts(BondStage.STRANGER), emptyMap()))

    @Test fun each_stage_opens_new_kinds() {
        fun kinds(stage: BondStage, own: String? = null) = told(facts(stage, own), 30).map { it.id.split(":")[1] }.toSet()
        val known = setOf("recallAct", "recallFirst", "recallPact", "recallBoon", "recallDays")
        assertEquals(known, kinds(BondStage.ACQUAINTANCE))
        assertEquals(known + setOf("gossip", "admitConfidant"), kinds(BondStage.CONFIDANT))
        assertEquals(known + setOf("gossip", "admitCompanion"), kinds(BondStage.COMPANION))
        assertEquals(known + setOf("gossip", "admitCompanion", "own"), kinds(BondStage.KIN, "Onwards."))
    }

    @Test fun kinds_take_turns_and_say_true_things() {
        val first = told(facts(BondStage.ACQUAINTANCE), 5)
        assertEquals("five kinds before any comes twice", 5, first.map { it.id.split(":")[1] }.toSet().size)
        val act = first.single { "recallAct" in it.id }.text
        assertTrue(act, "“Easy jog”" in act && "eleven days ago" in act)
    }

    @Test fun the_secret_is_for_kin_and_told_once() {
        assertNull(Memories.secret(facts(BondStage.COMPANION), emptyMap()))
        val secret = Memories.secret(facts(BondStage.KIN), emptyMap())
        assertNotNull(secret)
        assertNull(Memories.secret(facts(BondStage.KIN), mapOf(secret!!.id to 1)))
    }

    // ---- council ----

    private val sunday = LocalDate.parse("2026-06-07").toEpochDay()

    @Test fun the_council_opens_on_sunday_and_waits_until_tuesday() {
        assertNull(Council.openOn(sunday - 1))
        for (d in 0L..2L) assertEquals(sunday, Council.openOn(sunday + d))
        assertNull(Council.openOn(sunday + 3))
        assertEquals("Monday", 1, LocalDay.date(Council.week(sunday).first).dayOfWeek.value)
    }

    private fun seat(id: Long, voice: VoicePreset, vararg titles: String) =
        Council.Seat(id, "D$id", voice, titles.mapIndexed { i, t -> act(sunday - i, t) })

    private fun meet(vararg seats: Council.Seat, rest: List<Council.Seat> = emptyList(), week: Int = 0, heard: Map<String, Int> = emptyMap()) =
        Council.meet(seats.toList(), rest, sunday + 7 * week, heard)

    private fun situation(m: Council.Meeting): Situation =
        Scenes.between(m.left.voice, m.right.voice)[m.sceneId.substringAfterLast(':').toInt()].situation

    @Test fun the_scene_fits_what_was_done() {
        val poet = seat(1, VoicePreset.POET, "Read"); val coach = seat(2, VoicePreset.COACH, "Jog", "Jog", "Swim")
        val idlePoet = seat(1, VoicePreset.POET); val idleCoach = seat(2, VoicePreset.COACH)
        assertEquals(Situation.BOTH, situation(meet(poet, coach)!!))
        assertEquals(Situation.ONLY_A, situation(meet(poet, idleCoach)!!))
        assertEquals(Situation.ONLY_B, situation(meet(idlePoet, coach)!!))
        assertEquals(Situation.NONE, situation(meet(idlePoet, idleCoach)!!))
        assertNull("it takes two", meet(poet))
    }

    @Test fun of_two_alike_the_one_with_company_takes_the_first_part() {
        val m = meet(seat(1, VoicePreset.HERMIT), seat(2, VoicePreset.HERMIT, "Sit"))!!
        assertEquals(Situation.ONLY_A, situation(m))
        assertEquals(2L, m.left.daemonId)
    }

    @Test fun a_pair_says_everything_before_repeating_itself() {
        val heard = mutableMapOf<String, Int>()
        val seats = arrayOf(seat(1, VoicePreset.POET, "Read"), seat(2, VoicePreset.COACH, "Jog"))
        val scenes = Scenes.between(VoicePreset.POET, VoicePreset.COACH).count { it.situation == Situation.BOTH }
        repeat(scenes) { heard.merge(meet(*seats, week = it, heard = heard)!!.sceneId, 1, Int::plus) }
        assertEquals(scenes, heard.size)
    }

    @Test fun one_at_rest_looks_in_every_third_week() {
        val seats = arrayOf(seat(1, VoicePreset.POET, "Read"), seat(2, VoicePreset.COACH))
        val visits = (0 until 6).count { meet(*seats, rest = listOf(seat(3, VoicePreset.STOIC)), week = it)!!.right.daemonId == 3L ||
            meet(*seats, rest = listOf(seat(3, VoicePreset.STOIC)), week = it)!!.left.daemonId == 3L }
        assertEquals(2, visits)
    }
}
