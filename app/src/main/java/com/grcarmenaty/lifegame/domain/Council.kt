package com.grcarmenaty.lifegame.domain

import com.grcarmenaty.lifegame.data.entities.ActLog
import com.grcarmenaty.lifegame.domain.dialogue.VoiceBook
import com.grcarmenaty.lifegame.domain.dialogue.VoiceBook.Slot
import java.time.DayOfWeek
import java.time.temporal.TemporalAdjusters

/**
 * The weekly council. It meets on Sundays, looks back at the seven days
 * ending then, and stays open until Tuesday for whoever is late.
 */
object Council {

    data class Seat(val daemonId: Long, val name: String, val voice: VoicePreset, val acts: List<ActLog>) {
        fun daysInCompany(): Set<Long> = acts.map { it.day }.toSet()
    }

    data class Said(val daemonId: Long, val text: String)

    /** The Sunday whose council is open on [today], or null midweek. */
    fun openOn(today: Long): Long? {
        val sunday = LocalDay.date(today).with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY)).toEpochDay()
        return sunday.takeIf { today - it <= 2 }
    }

    /** The week a council on [sunday] looks back on, Monday first. */
    fun week(sunday: Long): LongRange = sunday - 6..sunday

    /**
     * Two daemons talk, about things that really happened. The one with
     * most days opens; who answers changes from week to week. Every third
     * week a daemon at rest looks in, if there is something to praise.
     */
    fun talk(seats: List<Seat>, atRest: List<Seat>, sunday: Long): List<Said> {
        if (seats.size < 2) return emptyList()
        val week = Math.floorDiv(sunday, 7L)
        val first = seats.sortedBy { it.daemonId }.maxBy { it.daysInCompany().size }
        val rest = seats.filter { it !== first }
        val second = rest[Math.floorMod(week, rest.size.toLong()).toInt()]
        fun speak(by: Seat, slot: Slot, vararg values: Pair<String, String>) =
            Said(by.daemonId, VoiceBook.say(by.voice, slot, week + by.daemonId, *values))
        fun aboutSelf(s: Seat) = s.act(0)?.let { speak(s, Slot.COUNCIL_SELF, "act" to it) } ?: speak(s, Slot.COUNCIL_QUIET)
        fun aboutOther(by: Seat, of: Seat) =
            of.act(1)?.let { speak(by, Slot.COUNCIL_OTHER, "other" to of.name, "act" to it) }

        return listOfNotNull(
            aboutSelf(first),
            aboutOther(second, first),
            aboutSelf(second),
            aboutOther(first, second),
            atRest.takeIf { it.isNotEmpty() && Math.floorMod(week, 3L) == 0L }
                ?.let { aboutOther(it[Math.floorMod(week, it.size.toLong()).toInt()], first) },
        )
    }

    /** The act done most this week, or the runner-up if there is one. */
    private fun Seat.act(rank: Int): String? {
        val titles = acts.groupingBy { it.title.trim() }.eachCount()
            .entries.sortedByDescending { it.value }.map { it.key }
        val title = titles.getOrNull(rank) ?: titles.lastOrNull() ?: return null
        return if (title.length <= 60) title else title.take(57).trimEnd() + "…"
    }
}
