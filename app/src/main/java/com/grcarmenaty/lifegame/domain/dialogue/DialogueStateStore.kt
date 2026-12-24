package com.grcarmenaty.lifegame.domain.dialogue

import com.grcarmenaty.lifegame.data.dao.DialogueDao
import com.grcarmenaty.lifegame.data.entities.CooldownPlay
import com.grcarmenaty.lifegame.data.entities.DaemonState
import com.grcarmenaty.lifegame.data.entities.LineSeen

/**
 * One batched read per [DialogueEngine.pickFor] call. Architect round 4
 * was clear: the toast click-handler cannot afford 4 sequential DAO
 * round-trips. We do exactly two reads (line_seen + cooldown_play) and
 * fold them into a single [DialogueState] snapshot.
 */
class DialogueStateStore(
    private val dao: DialogueDao,
    private val clock: () -> Long = System::currentTimeMillis,
) {

    suspend fun loadState(daemonId: Long): DialogueState {
        val seen = dao.lineSeenForDaemon(daemonId)
        val cooldowns = dao.activeCooldowns(daemonId, clock())

        val played = HashSet<String>(seen.size)
        val playCounts = HashMap<String, Int>(seen.size)
        val lastPlayedAt = HashMap<String, Long>(seen.size)
        for (row in seen) {
            played += row.lineId
            playCounts[row.lineId] = row.playCount
            lastPlayedAt[row.lineId] = row.lastPlayedAt
        }

        val inline = HashSet<String>()
        val screen = HashSet<String>()
        val both = HashSet<String>()
        for (row in cooldowns) {
            when (row.surface) {
                "INLINE" -> inline += row.cooldownGroup
                "SCREEN" -> screen += row.cooldownGroup
                "BOTH" -> both += row.cooldownGroup
            }
        }
        return DialogueState(played, playCounts, lastPlayedAt, inline, screen, both)
    }

    /** Counts a line by id; also used for memories, which have no [DialogueLine]. */
    suspend fun markSeen(daemonId: Long, id: String) {
        val prior = dao.lineSeen(daemonId, id)
        dao.upsertLineSeen(LineSeen(daemonId, id, lastPlayedAt = clock(), playCount = (prior?.playCount ?: 0) + 1))
    }

    suspend fun markPlayed(daemonId: Long, line: DialogueLine, surface: Surface) {
        val now = clock()
        markSeen(daemonId, line.id)
        if (line.onceKey != null) return // spent for good via line_seen
        val (group, days) = line.rest ?: return
        val surfaceTag = when {
            line.crossSurfaceCooldown -> "BOTH"
            surface == Surface.INLINE -> "INLINE"
            else -> "SCREEN"
        }
        dao.upsertCooldown(
            CooldownPlay(
                daemonId = daemonId,
                cooldownGroup = group,
                surface = surfaceTag,
                expiresAt = now + restMillis(days),
            )
        )
    }

    /** Lazy-create the dialogue state row on first dialogue event. */
    suspend fun ensureDaemonState(daemonId: Long): DaemonState {
        val existing = dao.daemonState(daemonId)
        if (existing != null) return existing
        val fresh = DaemonState(daemonId = daemonId)
        dao.upsertDaemonState(fresh)
        return fresh
    }

    private fun restMillis(days: Int): Long {
        // Slightly under n days, so a group used at 09:10 is free again
        // by 08:00 n days later instead of slipping a day each time.
        return days.coerceIn(1, MAX_COOLDOWN_DAYS) * DAY_MILLIS - 6 * HOUR_MILLIS
    }

    private companion object {
        const val HOUR_MILLIS = 3_600_000L
        const val DAY_MILLIS = 24 * HOUR_MILLIS
        const val MAX_COOLDOWN_DAYS = 30
    }
}
