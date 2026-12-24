package com.grcarmenaty.lifegame.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.grcarmenaty.lifegame.data.entities.BoonClaim
import kotlinx.coroutines.flow.Flow

@Dao
interface BoonClaimDao {
    @Insert
    suspend fun insert(claim: BoonClaim): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(claims: List<BoonClaim>)

    @Query("SELECT * FROM boon_claim WHERE daemonId = :daemonId ORDER BY id DESC")
    fun observeForDaemon(daemonId: Long): Flow<List<BoonClaim>>

    @Query("SELECT * FROM boon_claim WHERE daemonId = :daemonId ORDER BY id DESC")
    suspend fun forDaemon(daemonId: Long): List<BoonClaim>

    @Query("SELECT * FROM boon_claim WHERE id = :id")
    suspend fun byId(id: Long): BoonClaim?

    @Query("UPDATE boon_claim SET answer = :answer, askFrom = :askFrom WHERE id = :id")
    suspend fun answer(id: Long, answer: String, askFrom: Long?)

    @Query("SELECT * FROM boon_claim ORDER BY id ASC")
    suspend fun all(): List<BoonClaim>
}
