package com.grcarmenaty.lifegame.domain

import com.grcarmenaty.lifegame.data.entities.MinorQuest
import com.grcarmenaty.lifegame.domain.AskPlanner.Seat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AskPlannerTest {
    private var nextId = 1L
    private fun acts(n: Int, cadence: String = "DAILY", days: String? = null) =
        List(n) { MinorQuest(id = nextId++, majorQuestId = 1, title = "a$nextId", cadence = cadence, cadenceDays = days, createdAt = 0) }

    @Test fun never_more_than_three_each_or_five_in_all() {
        for (daemons in 1..9) for (day in 100L..130L) {
            val plan = AskPlanner.plan(List(daemons) { Seat(it + 1L, acts(8)) }, day)
            assertTrue(plan.values.all { it.size <= 3 })
            assertEquals(minOf(5, daemons * 3), plan.values.sumOf { it.size })
        }
    }

    @Test fun a_full_pantheon_takes_turns() {
        val seats = List(8) { Seat(it + 1L, acts(4)) }
        val heard = (0L until 8L).flatMap { d -> AskPlanner.plan(seats, d).filterValues { it.isNotEmpty() }.keys }.toSet()
        assertEquals((1L..8L).toSet(), heard)
    }

    @Test fun slow_rhythms_and_milestones_get_asked_even_in_a_crowd() {
        for (daemons in 1..7) {
            val seats = List(daemons) { Seat(it + 1L, acts(3) + acts(1, "WEEKLY") + acts(1, "ONE_OFF")) }
            val asked = (0L until 60L).flatMap { AskPlanner.plan(seats, it).values.flatten() }.groupingBy { it }.eachCount()
            seats.flatMap { it.available }.filter { it.cadence != "DAILY" }.forEach {
                assertTrue("$daemons daemons: ${it.cadence} asked ${asked[it.id]} times", (asked[it.id] ?: 0) >= 2)
            }
        }
    }

    @Test fun todays_own_day_comes_first_and_one_milestone_at_most() {
        val pinned = acts(1, "WEEKLY", days = "2")
        val plan = AskPlanner.plan(listOf(Seat(1, acts(3, "ONE_OFF") + pinned)), 5).getValue(1)
        assertEquals(pinned.single().id, plan.first())
        assertEquals(2, plan.size)
    }

    @Test fun a_leader_speaks_in_full_and_the_others_hush() {
        val plan = AskPlanner.plan(List(3) { Seat(it + 1L, acts(5)) }, 9, leaderId = 2)
        assertEquals(mapOf(1L to 1, 2L to 3, 3L to 1), plan.mapValues { it.value.size })
    }

    @Test fun every_act_gets_its_turn() {
        val all = acts(7)
        val asked = (0L until 40L).flatMap { AskPlanner.plan(listOf(Seat(1, all)), it).getValue(1) }.toSet()
        assertEquals(all.map { it.id }.toSet(), asked)
    }
}
