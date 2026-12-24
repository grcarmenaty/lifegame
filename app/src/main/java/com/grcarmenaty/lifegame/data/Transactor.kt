package com.grcarmenaty.lifegame.data

import androidx.room.RoomDatabase
import androidx.room.withTransaction

/**
 * Runs a block atomically. Lets the repository group writes that must
 * all land or none (completing an act, importing a backup) without
 * holding the database itself.
 */
interface Transactor {
    suspend fun <R> run(block: suspend () -> R): R
}

class RoomTransactor(private val db: RoomDatabase) : Transactor {
    override suspend fun <R> run(block: suspend () -> R): R = db.withTransaction { block() }
}
