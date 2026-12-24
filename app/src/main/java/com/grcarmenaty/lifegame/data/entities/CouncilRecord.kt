package com.grcarmenaty.lifegame.data.entities

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/** One weekly council, held or skipped (v0.1.0). */
@Serializable
@Entity(tableName = "council")
data class CouncilRecord(
    /** Local day of the Sunday it belongs to. */
    @PrimaryKey val sunday: Long,
    /** Local day it was answered; a late council leads from then on. */
    val heldOn: Long,
    /** Who leads until the next Sunday; null = skipped. No foreign key: a daemon may vanish. */
    val leaderId: Long?,
) {
    fun leadsOn(day: Long): Boolean = day in maxOf(sunday + 1, heldOn)..sunday + 7
}
