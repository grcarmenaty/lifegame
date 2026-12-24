package com.grcarmenaty.lifegame.domain.notify

import com.grcarmenaty.lifegame.domain.PantheonRepository.DaemonNudgeRow
import org.junit.Assert.assertEquals
import org.junit.Test

class NudgePolicyTest {
    private val today = 1_000_000L
    private fun row(id: Long, last: Long? = null, open: Boolean = true, on: Boolean = true) =
        DaemonNudgeRow(id, "d$id", on, last, open)

    private fun ids(vararg rows: DaemonNudgeRow, hour: Int = 12) =
        NudgePolicy.candidates(rows.toList(), hour, 11, 22, 8, today).map { it.daemonId }

    @Test fun longest_silent_goes_first() =
        assertEquals(listOf(3L, 2L, 1L), ids(row(1, 500), row(2, 100), row(3)))

    @Test fun one_a_day_for_the_whole_pantheon() =
        assertEquals(emptyList<Long>(), ids(row(1, today + 5), row(2)))

    @Test fun nothing_open_nothing_said() =
        assertEquals(listOf(2L), ids(row(1, open = false), row(2)))

    @Test fun muted_daemons_stay_muted() =
        assertEquals(emptyList<Long>(), ids(row(1, on = false)))

    @Test fun waits_for_the_chosen_hour_and_respects_quiet_hours() {
        assertEquals(emptyList<Long>(), ids(row(1), hour = 10))
        assertEquals(listOf(1L), ids(row(1), hour = 11))
        assertEquals(emptyList<Long>(), ids(row(1), hour = 22))
    }
}
