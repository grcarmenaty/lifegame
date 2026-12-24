package com.grcarmenaty.lifegame.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.grcarmenaty.lifegame.data.entities.CouncilRecord
import kotlinx.coroutines.flow.Flow

@Dao
interface CouncilDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: CouncilRecord)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(records: List<CouncilRecord>)

    @Query("SELECT * FROM council ORDER BY sunday DESC LIMIT 2")
    fun observeLatest(): Flow<List<CouncilRecord>>

    @Query("SELECT * FROM council ORDER BY sunday DESC LIMIT 2")
    suspend fun latest(): List<CouncilRecord>

    @Query("SELECT * FROM council ORDER BY sunday ASC")
    suspend fun all(): List<CouncilRecord>

    @Query("DELETE FROM council")
    suspend fun deleteAll()
}
