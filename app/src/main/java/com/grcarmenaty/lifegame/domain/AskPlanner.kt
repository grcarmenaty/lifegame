package com.grcarmenaty.lifegame.domain

import com.grcarmenaty.lifegame.data.entities.MinorQuest

/**
 * Decides what the pantheon asks for today: one to three acts per
 * daemon, five in all. Everything else stays available behind "I can do
 * more". A short list is the point; twelve open quests is a backlog, not
 * a conversation.
 *
 * Pure and stable: the same day with the same quests gives the same
 * asks, however many have already been done or declined, so nothing
 * jumps into the list as the user works through it.
 */
object AskPlanner {

    const val MAX_TOTAL = 5
    const val MAX_PER_DAEMON = 3

    /** [available]: acts that could be done at the start of today. */
    data class Seat(
        val daemonId: Long,
        val available: List<MinorQuest>,
        /** One act only today, after a return the user wanted small. */
        val isLight: Boolean = false,
    )

    /** [leader] was chosen at council: it speaks first, the others ask for one act. */
    fun plan(seats: List<Seat>, day: Long, leader: Long? = null): Map<Long, List<Long>> {
        // A leader that has vanished or rests leads nobody.
        val leaderId = leader?.takeIf { id -> seats.any { it.daemonId == id && it.available.isNotEmpty() } }
        val queues = seats.associate { seat ->
            val hushed = leaderId != null && seat.daemonId != leaderId
            val limit = if (hushed || seat.isLight) 1 else MAX_PER_DAEMON
            seat.daemonId to rank(seat, day).take(limit)
        }
        val asks = seats.associate { it.daemonId to mutableListOf<Long>() }
        var left = MAX_TOTAL

        // The leader speaks first and in full.
        queues[leaderId]?.forEach { if (left > 0) { asks.getValue(leaderId!!) += it.id; left-- } }

        // Then everyone in turn; who starts changes each day, so with a
        // full pantheon the ones left out are not always the same.
        val others = seats.map { it.daemonId }.filter { it != leaderId && queues.getValue(it).isNotEmpty() }
        if (others.isEmpty()) return asks
        val first = Math.floorMod(day, others.size.toLong()).toInt()
        val order = others.drop(first) + others.take(first)
        for (round in 0 until MAX_PER_DAEMON) for (id in order) {
            val next = queues.getValue(id).getOrNull(round) ?: continue
            if (left > 0) { asks.getValue(id) += next.id; left-- }
        }
        return asks
    }

    /**
     * Today's own first (weeklies pinned to this weekday), then mostly
     * daily acts. Some days a slower act or a one-off opens instead:
     * with several daemons only the first act or two get asked at all.
     * At most one one-off: milestones are chosen, not assigned.
     */
    private fun rank(seat: Seat, day: Long): List<MinorQuest> {
        val acts = seat.available
        fun shuffled(list: List<MinorQuest>) = list.sortedBy { mix(it.id, day) }
        val pinned = acts.filter { it.cadence == MinorQuest.CADENCE_WEEKLY && !it.cadenceDays.isNullOrBlank() }
        val daily = shuffled(acts.filter { it.cadence == MinorQuest.CADENCE_DAILY })
        val slow = shuffled(
            acts.filter { it.cadence == MinorQuest.CADENCE_WEEKLY && it !in pinned }
        ) + shuffled(acts.filter { it.cadence == MinorQuest.CADENCE_MONTHLY })
        val oneOff = shuffled(acts.filter { it.cadence == MinorQuest.CADENCE_ONE_OFF }).take(1)

        val woven = buildList {
            addAll(daily.take(2)); addAll(slow.take(1))
            addAll(daily.drop(2)); addAll(slow.drop(1))
        }
        val opener = when (Math.floorMod(mix(seat.daemonId + 7919, day), 7)) {
            0, 1 -> slow.firstOrNull()
            2 -> oneOff.firstOrNull()
            else -> null
        }
        return (pinned + listOfNotNull(opener) + woven + oneOff).distinct()
    }

    private fun mix(id: Long, day: Long): Int =
        ((id * 31 + day) * -7046029254386353131L ushr 33).toInt()
}
