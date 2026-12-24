package com.grcarmenaty.lifegame.domain.notify

import com.grcarmenaty.lifegame.domain.PantheonRepository.DaemonNudgeRow
import com.grcarmenaty.lifegame.domain.bond.BondStage
import com.grcarmenaty.lifegame.domain.notify.NudgePolicy.Decision
import org.junit.Assert.assertEquals
import org.junit.Test

class NudgePolicyTest {
    private val today = 1_000_000L
    private fun row(
        id: Long, last: Long? = null, open: Boolean = true, on: Boolean = true,
        pact: Boolean = true, stage: BondStage = BondStage.STRANGER,
    ) = DaemonNudgeRow(id, "d$id", on, last, open, pact, stage)

    private fun decide(vararg rows: DaemonNudgeRow, hour: Int = 12, away: Long = 0, sent: Boolean = false) =
        NudgePolicy.decide(rows.toList(), hour, 11, 22, 8, today, away, sent)

    private fun ids(d: Decision): List<Long> = when (d) {
        Decision.Silence -> emptyList()
        is Decision.Nudge -> d.from.map { it.daemonId }
        is Decision.Letter -> listOf(-d.from.daemonId)
    }

    @Test fun longest_silent_goes_first() =
        assertEquals(listOf(3L, 2L, 1L), ids(decide(row(1, 500), row(2, 100), row(3))))

    @Test fun one_a_day_for_the_whole_pantheon() =
        assertEquals(Decision.Silence, decide(row(1, today + 5), row(2)))

    @Test fun nothing_open_nothing_said() =
        assertEquals(listOf(2L), ids(decide(row(1, open = false), row(2))))

    @Test fun muted_daemons_stay_muted() {
        assertEquals(Decision.Silence, decide(row(1, on = false)))
        assertEquals(Decision.Silence, decide(row(1, on = false), away = 7))
    }

    @Test fun waits_for_the_chosen_hour_and_respects_quiet_hours() {
        assertEquals(Decision.Silence, decide(row(1), hour = 10))
        assertEquals(listOf(1L), ids(decide(row(1), hour = 11)))
        assertEquals(Decision.Silence, decide(row(1), hour = 22))
        assertEquals(Decision.Silence, decide(row(1), hour = 22, away = 7))
    }

    @Test fun stops_after_three_days_then_writes_one_letter() {
        assertEquals(listOf(1L), ids(decide(row(1), away = 3)))
        for (day in 4L..6L) assertEquals(Decision.Silence, decide(row(1), away = day))
        val closest = row(2, open = false, stage = BondStage.CONFIDANT)
        assertEquals(listOf(-2L), ids(decide(row(1), closest, away = 7)))
        assertEquals("a phone that was off still gets it", listOf(-1L), ids(decide(row(1), away = 9)))
        assertEquals(Decision.Silence, decide(row(1), away = 8, sent = true))
        assertEquals("a daemon at ease doesn't write", Decision.Silence, decide(row(1, pact = false), away = 7))
    }
}
