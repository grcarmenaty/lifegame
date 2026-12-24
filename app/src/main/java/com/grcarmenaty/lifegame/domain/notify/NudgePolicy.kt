package com.grcarmenaty.lifegame.domain.notify

import com.grcarmenaty.lifegame.domain.PantheonRepository.DaemonNudgeRow

/**
 * Who, if anyone, may write to the user right now. Pure, so the rules
 * can be tested without WorkManager:
 *
 *  - one message a day for the whole pantheon, however many daemons;
 *  - not before the hour the user chose, never in quiet hours;
 *  - only a daemon with something open, longest silent first;
 *  - after three days without a visit they stop;
 *  - on the seventh day one letter arrives, then nothing.
 */
object NudgePolicy {

    sealed interface Decision {
        data object Silence : Decision
        /** Try these in order until one has something to say. */
        data class Nudge(val from: List<DaemonNudgeRow>) : Decision
        data class Letter(val from: DaemonNudgeRow) : Decision
    }

    const val STOP_AFTER_DAYS = 3
    const val LETTER_AFTER_DAYS = 7

    fun decide(
        daemons: List<DaemonNudgeRow>,
        hour: Int,
        notBeforeHour: Int,
        quietStart: Int,
        quietEnd: Int,
        startOfToday: Long,
        /** Local days since the app was last opened. */
        daysAway: Long,
        /** A letter has already gone out since then. */
        letterSent: Boolean,
    ): Decision {
        if (hour < notBeforeHour) return Decision.Silence
        if (NotificationPrefs.isQuietHour(hour, quietStart, quietEnd)) return Decision.Silence
        if (daemons.any { (it.lastNudgeAt ?: 0L) >= startOfToday }) return Decision.Silence
        val awake = daemons.filter { it.notificationsEnabled }
        if (daysAway >= LETTER_AFTER_DAYS) {
            // From whoever is closest.
            val writer = awake.filter { it.hasActivePact }.maxByOrNull { it.stage }
            return if (letterSent || writer == null) Decision.Silence else Decision.Letter(writer)
        }
        if (daysAway > STOP_AFTER_DAYS) return Decision.Silence
        val open = awake.filter { it.hasOpenQuest }.sortedBy { it.lastNudgeAt ?: 0L }
        return if (open.isEmpty()) Decision.Silence else Decision.Nudge(open)
    }
}
