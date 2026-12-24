package com.grcarmenaty.lifegame.domain

import com.grcarmenaty.lifegame.data.entities.ActLog
import com.grcarmenaty.lifegame.domain.dialogue.Scenes
import com.grcarmenaty.lifegame.domain.dialogue.Scenes.Part
import com.grcarmenaty.lifegame.domain.dialogue.Scenes.Situation
import java.time.DayOfWeek
import java.time.temporal.TemporalAdjusters

/**
 * The weekly council. It meets on Sundays, looks back at the seven days
 * ending then, and stays open until Tuesday for whoever is late.
 */
object Council {

    data class Seat(val daemonId: Long, val name: String, val voice: VoicePreset, val acts: List<ActLog>) {
        fun daysInCompany(): Set<Long> = acts.map { it.day }.toSet()

        /** What was done and how often, most first. */
        fun tally(): List<Pair<String, Int>> =
            acts.groupingBy { it.title.trim() }.eachCount().toList().sortedByDescending { it.second }
    }

    data class Said(val daemonId: Long, val text: String)

    /** Something the user may say once the two have finished. */
    data class Aside(val say: String, val reply: Said)

    /** Two daemons and the conversation they have this week. */
    data class Meeting(
        val sceneId: String,
        val left: Seat,
        val right: Seat,
        val talk: List<Said>,
        val asides: List<Aside>,
    )

    /** The Sunday whose council is open on [today], or null midweek. */
    fun openOn(today: Long): Long? {
        val sunday = LocalDay.date(today).with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY)).toEpochDay()
        return sunday.takeIf { today - it <= 2 }
    }

    /** The week a council on [sunday] looks back on, Monday first. */
    fun week(sunday: Long): LongRange = sunday - 6..sunday

    /**
     * Who talks, and which conversation they have. The daemon with most
     * days is always there; who joins changes from week to week, and
     * every third week it is one at rest, looking in.
     *
     * [heard] says how often each scene has played, so a pair works
     * through all it has to say before repeating itself.
     */
    fun meet(seats: List<Seat>, atRest: List<Seat>, sunday: Long, heard: Map<String, Int>): Meeting? {
        if (seats.size < 2) return null
        val week = Math.floorDiv(sunday, 7L)
        val first = seats.sortedBy { it.daemonId }.maxBy { it.daysInCompany().size }
        val others = atRest.takeIf { it.isNotEmpty() && Math.floorMod(week, 3L) == 0L }
            ?: seats.filter { it !== first }
        val second = others[Math.floorMod(week, others.size.toLong()).toInt()]

        val (a, b) = listOf(first, second).sortedWith(compareBy({ it.voice }, { it.daemonId }))
        val scenes = Scenes.between(a.voice, b.voice).withIndex().toList()
        // Two of the same voice share their lines, so either can be A.
        val swap = a.voice == b.voice && a.acts.isEmpty() && b.acts.isNotEmpty()
        val (one, two) = if (swap) b to a else a to b
        val situation = when {
            one.acts.isNotEmpty() && two.acts.isNotEmpty() -> Situation.BOTH
            one.acts.isNotEmpty() -> Situation.ONLY_A
            two.acts.isNotEmpty() -> Situation.ONLY_B
            else -> Situation.NONE
        }
        fun id(index: Int) = "scene:${Scenes.key(a.voice, b.voice)}:$index"
        val (index, scene) = scenes.filter { it.value.situation == situation }.minBy { heard[id(it.index)] ?: 0 }

        fun fill(text: String): String = listOf(
            "{a}" to one.name.trim(), "{b}" to two.name.trim(),
            "{actA}" to one.mostDone(), "{actB}" to two.mostDone(),
        ).fold(text) { line, (key, value) -> if (value == null) line else line.replace(key, value) }
        fun said(by: Part, text: String) = Said((if (by == Part.A) one else two).daemonId, fill(text))
        return Meeting(
            sceneId = id(index),
            left = one,
            right = two,
            talk = scene.turns.map { said(it.by, it.text) },
            asides = scene.you.map { Aside(fill(it.say), said(it.by, it.reply)) },
        )
    }

    /** The act done most this week. */
    private fun Seat.mostDone(): String? = tally().firstOrNull()?.first
        ?.let { if (it.length <= 60) it else it.take(57).trimEnd() + "…" }
}
