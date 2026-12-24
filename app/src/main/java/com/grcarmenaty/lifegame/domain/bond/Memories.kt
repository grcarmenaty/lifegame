package com.grcarmenaty.lifegame.domain.bond

import com.grcarmenaty.lifegame.data.entities.ActLog
import com.grcarmenaty.lifegame.data.entities.BoonClaim
import com.grcarmenaty.lifegame.data.entities.MajorQuest
import com.grcarmenaty.lifegame.domain.LocalDay
import com.grcarmenaty.lifegame.domain.VoicePreset
import com.grcarmenaty.lifegame.domain.dialogue.VoiceBook
import com.grcarmenaty.lifegame.domain.dialogue.VoiceBook.Slot
import java.time.format.TextStyle
import java.util.Locale

/**
 * What a daemon can say that only it could: things that really happened,
 * things it admits as the two grow closer, and what it has noticed about
 * the others. Everything here comes from records, so nothing is claimed
 * that didn't happen.
 */
object Memories {

    data class Facts(
        val daemonId: Long,
        val voice: VoicePreset,
        val stage: BondStage,
        val today: Long,
        val metOn: Long,
        val firstAct: ActLog?,
        val recentActs: List<ActLog>,
        val closedPacts: List<MajorQuest>,
        val claims: List<BoonClaim>,
        /** Names of daemons the user did something for this past week. */
        val others: List<String>,
        val ownLine: String?,
    )

    /** [id] goes into `line_seen`, so nothing is told twice too soon. */
    data class Memory(val id: String, val text: String)

    /** Told once, some morning after becoming kin. */
    fun secret(f: Facts, played: Map<String, Int>): Memory? =
        if (f.stage == BondStage.KIN && "$PREFIX${Slot.SECRET.key}:0" !in played) say(f, Slot.SECRET, 0) else null

    /** Whether this is a day for remembering: about two in five. */
    fun isDayForOne(daemonId: Long, day: Long): Boolean = Math.floorMod(mix(daemonId, day), 5) < 2

    /** The kind told least so far, then the line told least within it. */
    fun pick(f: Facts, played: Map<String, Int>): Memory? {
        val kinds = kinds(f)
        val chosen = kinds.minWithOrNull(
            compareBy<Pair<Slot?, List<Pair<String, String>>>> { (slot, _) -> timesTold(slot, played) }
                .thenBy { (slot, _) -> mix(f.daemonId + (slot?.ordinal ?: 99), f.today) }
        ) ?: return null
        val slot = chosen.first ?: return Memory(OWN_LINE, f.ownLine!!)
        val index = VoiceBook.lines(f.voice, slot).indices.minBy { played["$PREFIX${slot.key}:$it"] ?: 0 }
        return say(f, slot, index, *chosen.second.toTypedArray())
    }

    private fun kinds(f: Facts): List<Pair<Slot?, List<Pair<String, String>>>> = buildList {
        if (f.stage < BondStage.ACQUAINTANCE) return@buildList
        fun <T> List<T>.oneOf(): T? = if (isEmpty()) null else this[Math.floorMod(mix(f.daemonId, f.today), size)]

        // Two days at least: "yesterday" is a report, not a memory.
        f.recentActs.filter { f.today - it.day in 2..60 && it.title.isTellable() }.oneOf()?.let {
            add(Slot.RECALL_ACT to listOf("act" to it.title, "when" to describe(it.day, f.today)))
        }
        val met = f.today - f.metOn
        f.firstAct?.takeIf { met >= 14 && it.title.isTellable() }?.let {
            add(Slot.RECALL_FIRST to listOf("act" to it.title))
        }
        f.closedPacts.filter { p -> p.closedAt?.let { f.today - LocalDay.of(it) >= 3 } == true && p.title.isTellable() }
            .oneOf()?.let { add(Slot.RECALL_PACT to listOf("pact" to it.title)) }
        f.claims.filter { f.today - it.day >= 5 && it.answer == BoonClaim.GOOD && it.text.isTellable() }
            .oneOf()?.let { add(Slot.RECALL_BOON to listOf("boon" to it.text)) }
        if (met >= 30) add(Slot.RECALL_DAYS to listOf("days" to met.toString()))
        if (f.stage >= BondStage.CONFIDANT) {
            f.others.oneOf()?.let { add(Slot.GOSSIP to listOf("other" to it)) }
        }
        if (f.stage == BondStage.CONFIDANT) add(Slot.ADMIT_CONFIDANT to emptyList())
        if (f.stage >= BondStage.COMPANION) add(Slot.ADMIT_COMPANION to emptyList())
        if (f.stage == BondStage.KIN && !f.ownLine.isNullOrBlank()) add(null to emptyList())
    }

    private fun timesTold(slot: Slot?, played: Map<String, Int>): Int =
        if (slot == null) played[OWN_LINE] ?: 0
        else played.entries.sumOf { (id, n) -> if (id.startsWith("$PREFIX${slot.key}:")) n else 0 }

    private fun say(f: Facts, slot: Slot, index: Int, vararg values: Pair<String, String>) =
        Memory("$PREFIX${slot.key}:$index", VoiceBook.say(f.voice, slot, index.toLong(), *values))

    /** Long titles read badly inside a sentence. */
    private fun String.isTellable() = isNotBlank() && length <= 60

    /** "on Tuesday", "eleven days ago", "last month", "in March". */
    fun describe(day: Long, today: Long): String {
        val then = LocalDay.date(day)
        val now = LocalDay.date(today)
        val ago = today - day
        return when {
            ago <= 0 -> "today"
            ago == 1L -> "yesterday"
            ago <= 6 -> "on " + then.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
            ago <= 20 -> "${NUMBERS[ago.toInt() - 7]} days ago"
            ago <= 27 -> "three weeks ago"
            then.withDayOfMonth(1).plusMonths(1) == now.withDayOfMonth(1) -> "last month"
            else -> "in " + then.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH) +
                if (then.year < now.year) " last year".takeIf { then.year == now.year - 1 } ?: " ${then.year}" else ""
        }
    }

    private val NUMBERS = listOf(
        "seven", "eight", "nine", "ten", "eleven", "twelve", "thirteen",
        "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen", "twenty",
    )

    private const val PREFIX = "memory:"
    private const val OWN_LINE = "memory:own"

    private fun mix(a: Long, b: Long): Int = ((a * 31 + b) * -7046029254386353131L ushr 33).toInt()
}
