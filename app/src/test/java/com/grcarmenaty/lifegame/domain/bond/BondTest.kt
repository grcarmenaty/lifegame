package com.grcarmenaty.lifegame.domain.bond

import com.grcarmenaty.lifegame.data.entities.ActLog
import com.grcarmenaty.lifegame.data.entities.BoonClaim
import com.grcarmenaty.lifegame.data.entities.MajorQuest
import com.grcarmenaty.lifegame.domain.Council
import com.grcarmenaty.lifegame.domain.LocalDay
import com.grcarmenaty.lifegame.domain.VoicePreset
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

    @Test fun they_talk_about_what_was_done() {
        val talk = Council.talk(listOf(seat(1, VoicePreset.POET, "Read"), seat(2, VoicePreset.COACH, "Jog", "Jog", "Swim")), emptyList(), sunday)
        assertEquals(listOf(2L, 1L, 1L, 2L), talk.map { it.daemonId })
        assertTrue("“Jog”" in talk[0].text)
        assertTrue(talk[1].text, "D2" in talk[1].text && "“Swim”" in talk[1].text)
        assertTrue(talk.none { "{" in it.text })
    }

    @Test fun an_empty_week_is_told_without_praise_or_blame() {
        val seats = listOf(seat(1, VoicePreset.POET), seat(2, VoicePreset.COACH))
        assertEquals(2, Council.talk(seats, listOf(seat(3, VoicePreset.STOIC)), sunday).size)
        assertTrue(Council.talk(seats.take(1), emptyList(), sunday).isEmpty())
    }

    @Test fun one_at_rest_looks_in_every_third_week() {
        val seats = listOf(seat(1, VoicePreset.POET, "Read"), seat(2, VoicePreset.COACH))
        val visits = (0L until 6L).count { w -> Council.talk(seats, listOf(seat(3, VoicePreset.STOIC)), sunday + 7 * w).any { it.daemonId == 3L } }
        assertEquals(2, visits)
    }
}
