package com.grcarmenaty.lifegame.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.grcarmenaty.lifegame.data.entities.ActLog
import kotlinx.coroutines.flow.Flow

@Dao
interface ActLogDao {

    @Insert
    suspend fun insert(row: ActLog): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(rows: List<ActLog>)

    @Query("SELECT * FROM act_log WHERE daemonId = :daemonId AND completedAt >= :sinceMillis ORDER BY id ASC")
    fun observeSince(daemonId: Long, sinceMillis: Long): Flow<List<ActLog>>

    @Query("SELECT * FROM act_log WHERE minorId = :minorId ORDER BY id DESC LIMIT 1")
    suspend fun latestForMinor(minorId: Long): ActLog?

    @Query("SELECT * FROM act_log WHERE id = :id")
    suspend fun byId(id: Long): ActLog?

    /**
     * Days of company per pact: one day counts once however many acts it
     * held, at the worth of its weightiest act.
     */
    @Query("""
        SELECT majorId, SUM(worth) AS company FROM (
            SELECT majorId, day, MAX(company) AS worth FROM act_log
            WHERE daemonId = :daemonId GROUP BY majorId, day
        ) GROUP BY majorId
    """)
    fun observeCompanyByMajor(daemonId: Long): Flow<List<MajorCompany>>

    @Query("SELECT MAX(day) FROM act_log WHERE daemonId = :daemonId")
    fun observeLastDay(daemonId: Long): Flow<Long?>

    /** Company across all of a daemon's pacts, past ones included. */
    @Query("SELECT COALESCE(SUM(worth), 0) FROM (SELECT MAX(company) AS worth FROM act_log WHERE daemonId = :daemonId GROUP BY day)")
    fun observeCompanyOfDaemon(daemonId: Long): Flow<Int>

    @Query("SELECT COALESCE(SUM(worth), 0) FROM (SELECT MAX(company) AS worth FROM act_log WHERE daemonId = :daemonId GROUP BY day)")
    suspend fun companyOfDaemon(daemonId: Long): Int

    @Query("SELECT * FROM act_log WHERE daemonId = :daemonId ORDER BY id ASC LIMIT 1")
    suspend fun first(daemonId: Long): ActLog?

    @Query("SELECT * FROM act_log WHERE day BETWEEN :from AND :to ORDER BY id ASC")
    suspend fun between(from: Long, to: Long): List<ActLog>

    @Query("SELECT COALESCE(SUM(worth), 0) FROM (SELECT MAX(company) AS worth FROM act_log WHERE majorId = :majorId GROUP BY day)")
    suspend fun companyOfMajor(majorId: Long): Int

    @Query("SELECT * FROM act_log WHERE majorId = :majorId ORDER BY id ASC")
    suspend fun forMajor(majorId: Long): List<ActLog>

    @Query("DELETE FROM act_log WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM act_log ORDER BY id ASC")
    suspend fun all(): List<ActLog>
}

data class MajorCompany(val majorId: Long, val company: Int)
