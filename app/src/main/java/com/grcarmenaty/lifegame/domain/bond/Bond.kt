package com.grcarmenaty.lifegame.domain.bond

import com.grcarmenaty.lifegame.data.entities.MajorQuest

/**
 * How close a daemon and the user are. A stage takes days of company
 * and pacts seen through, and is never lost: time apart changes a
 * daemon's tone, not where the two of them stand.
 */
enum class BondStage(
    val days: Int,
    val pacts: Int,
    val title: String,
    /** "You and Moss are … now." */
    val together: String,
    /** What the stage changes, in the app's words. */
    val brings: String,
) {
    STRANGER(0, 0, "Stranger", "strangers", "They introduce themselves."),
    ACQUAINTANCE(3, 0, "Acquaintance", "acquaintances", "From here on they remember things you did together."),
    CONFIDANT(12, 1, "Confidant", "confidants", "They'll tell you things about themselves, and about the others."),
    COMPANION(30, 2, "Companion", "companions", "They trust you with what they don't say aloud."),
    KIN(60, 4, "Kin", "kin", "One day soon they'll tell you a secret. And you can write a line for them to say."),
    ;

    val next: BondStage? get() = entries.getOrNull(ordinal + 1)

    companion object {
        fun of(ordinal: Int): BondStage = entries[ordinal.coerceIn(0, entries.lastIndex)]
    }
}

data class Bond(val days: Int, val pacts: Int) {
    val stage: BondStage = BondStage.entries.last { days >= it.days && pacts >= it.pacts }

    /** What the next stage still takes, in words. Null at the top. */
    fun untilNext(): String? {
        val next = stage.next ?: return null
        val days = (next.days - days).coerceAtLeast(0)
        val pacts = (next.pacts - pacts).coerceAtLeast(0)
        return listOfNotNull(
            if (days > 0) "$days more ${if (days == 1) "day" else "days"} of company" else null,
            if (pacts > 0) "$pacts more ${if (pacts == 1) "pact" else "pacts"} seen through" else null,
        ).joinToString(" and ")
    }
}

/**
 * Before v0.1.0 closeness was a decaying point total with levels 0 to 4.
 * Those map one to one onto the stages. The migration does this in SQL;
 * this is for older backups.
 */
object OldLevels {
    private val thresholds = listOf(10, 35, 85, 160)

    fun levelFor(points: Int): Int = thresholds.count { points >= it }

    /** Formats v1 and v2 had no points either. */
    fun pointsFrom(majors: List<MajorQuest>): Int =
        majors.count { it.completed } * 25 + majors.sumOf { minOf(it.progressCount, it.thresholdCount) }
}
