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

    @Query("SELECT grantedBoonId FROM act_log WHERE daemonId = :daemonId AND grantedBoonId IS NOT NULL ORDER BY id DESC LIMIT 1")
    suspend fun latestGrantedBoonId(daemonId: Long): Long?

    @Query("DELETE FROM act_log WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM act_log ORDER BY id ASC")
    suspend fun all(): List<ActLog>
}
