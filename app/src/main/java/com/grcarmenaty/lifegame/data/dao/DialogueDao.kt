package com.grcarmenaty.lifegame.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.grcarmenaty.lifegame.data.entities.CooldownPlay
import com.grcarmenaty.lifegame.data.entities.DaemonState
import com.grcarmenaty.lifegame.data.entities.LineSeen

@Dao
interface DialogueDao {

    // ---- line_seen ----

    @Query("SELECT * FROM line_seen WHERE daemonId = :daemonId")
    suspend fun lineSeenForDaemon(daemonId: Long): List<LineSeen>

    @Query("SELECT * FROM line_seen WHERE daemonId = :daemonId AND lineId = :lineId")
    suspend fun lineSeen(daemonId: Long, lineId: String): LineSeen?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLineSeen(row: LineSeen)

    @Query("DELETE FROM line_seen")
    suspend fun deleteAllLineSeen()

    @Query("SELECT * FROM line_seen")
    suspend fun allLineSeen(): List<LineSeen>

    // ---- cooldown_play ----

    @Query("SELECT * FROM cooldown_play WHERE daemonId = :daemonId AND expiresAt > :now")
    suspend fun activeCooldowns(daemonId: Long, now: Long): List<CooldownPlay>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCooldown(row: CooldownPlay)

    @Query("DELETE FROM cooldown_play WHERE expiresAt <= :now")
    suspend fun deleteExpiredCooldowns(now: Long)

    @Query("DELETE FROM cooldown_play")
    suspend fun deleteAllCooldowns()

    @Query("SELECT * FROM cooldown_play")
    suspend fun allCooldowns(): List<CooldownPlay>

    // ---- daemon_state ----

    @Query("SELECT * FROM daemon_state WHERE daemonId = :daemonId")
    suspend fun daemonState(daemonId: Long): DaemonState?

    @Query("SELECT * FROM daemon_state WHERE daemonId = :daemonId")
    fun observeDaemonState(daemonId: Long): kotlinx.coroutines.flow.Flow<DaemonState?>

    @Query("SELECT * FROM daemon_state")
    fun observeAllDaemonState(): kotlinx.coroutines.flow.Flow<List<DaemonState>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDaemonState(row: DaemonState)

    @Query("UPDATE daemon_state SET majorsClosedTotal = majorsClosedTotal + 1 WHERE daemonId = :daemonId")
    suspend fun incrementMajorsClosed(daemonId: Long)

    /**
     * Counts a day of conversation: at most one per local day, however
     * many greetings the day shows.
     */
    @Query("""
        UPDATE daemon_state
        SET conversationsHad = conversationsHad +
                (CASE WHEN lastConversationAt IS NULL OR lastConversationAt < :startOfDay THEN 1 ELSE 0 END),
            firstConversationAt = COALESCE(firstConversationAt, :at),
            lastConversationAt = :at
        WHERE daemonId = :daemonId
    """)
    suspend fun recordConversation(daemonId: Long, at: Long, startOfDay: Long)

    @Query("UPDATE daemon_state SET greetingText = :text, greetingKey = :key, greetingMinorId = :minorId, greetingLineId = :lineId WHERE daemonId = :daemonId")
    suspend fun saveGreeting(daemonId: Long, text: String, key: String, minorId: Long?, lineId: String?)

    @Query("UPDATE daemon_state SET wishesSpentTotal = wishesSpentTotal + 1 WHERE daemonId = :daemonId")
    suspend fun incrementWishesSpent(daemonId: Long)

    @Query("UPDATE daemon_state SET notificationsEnabled = :enabled WHERE daemonId = :daemonId")
    suspend fun setNotificationsEnabled(daemonId: Long, enabled: Boolean)

    @Query("UPDATE daemon_state SET lastNudgeAt = :at WHERE daemonId = :daemonId")
    suspend fun recordNudge(daemonId: Long, at: Long)

    // ---- v0.0.10 attention economy ----

    @Query("DELETE FROM daemon_state")
    suspend fun deleteAllDaemonState()

    @Query("SELECT * FROM daemon_state")
    suspend fun allDaemonState(): List<DaemonState>

    // ---- bulk insert (import path) ----

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllLineSeen(rows: List<LineSeen>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllCooldowns(rows: List<CooldownPlay>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllDaemonState(rows: List<DaemonState>)

    @Query("UPDATE daemon_state SET stageSeen = :stage WHERE daemonId = :daemonId AND stageSeen < :stage")
    suspend fun setStageSeen(daemonId: Long, stage: Int)

    @Query("UPDATE daemon_state SET ownLine = :line WHERE daemonId = :daemonId")
    suspend fun setOwnLine(daemonId: Long, line: String?)

    @Query("UPDATE daemon_state SET lastVisitDay = :day, awaySince = :awaySince WHERE daemonId = :daemonId")
    suspend fun recordVisit(daemonId: Long, day: Long, awaySince: Long?)

    @Query("UPDATE daemon_state SET nearSince = :day WHERE daemonId = :daemonId")
    suspend fun markNear(daemonId: Long, day: Long)

    /** The return is answered: the daemon is near again. */
    @Query("UPDATE daemon_state SET awaySince = NULL, nearSince = :day, lightOn = :lightOn WHERE daemonId = :daemonId")
    suspend fun comeNear(daemonId: Long, day: Long, lightOn: Long?)
}
