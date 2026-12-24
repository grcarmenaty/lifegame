package com.grcarmenaty.lifegame.domain.notify

import com.grcarmenaty.lifegame.domain.PantheonRepository.DaemonNudgeRow

/**
 * Who, if anyone, may send a notification right now. Pure, so the rules
 * can be tested without WorkManager:
 *
 *  - one a day for the whole pantheon, however many daemons there are;
 *  - not before the hour the user chose, never in quiet hours;
 *  - only a daemon that has something open to do;
 *  - whoever has been quiet longest goes first.
 */
object NudgePolicy {

    fun candidates(
        daemons: List<DaemonNudgeRow>,
        hour: Int,
        notBeforeHour: Int,
        quietStart: Int,
        quietEnd: Int,
        startOfToday: Long,
    ): List<DaemonNudgeRow> {
        if (hour < notBeforeHour) return emptyList()
        if (NotificationPrefs.isQuietHour(hour, quietStart, quietEnd)) return emptyList()
        if (daemons.any { (it.lastNudgeAt ?: 0L) >= startOfToday }) return emptyList()
        return daemons
            .filter { it.notificationsEnabled && it.hasOpenQuest }
            .sortedBy { it.lastNudgeAt ?: 0L }
    }
}
