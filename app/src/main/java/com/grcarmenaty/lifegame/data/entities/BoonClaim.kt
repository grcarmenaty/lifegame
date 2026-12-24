package com.grcarmenaty.lifegame.data.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/**
 * A boon the user claimed (v0.0.20). The daemon mentions it that day and
 * asks how it was afterwards. [text] is a snapshot: the boon may be
 * reworded or deleted later.
 */
@Serializable
@Entity(
    tableName = "boon_claim",
    foreignKeys = [
        ForeignKey(
            entity = Daemon::class,
            parentColumns = ["id"],
            childColumns = ["daemonId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("daemonId")],
)
data class BoonClaim(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val daemonId: Long,
    val text: String,
    /** Local day it was claimed, see [com.grcarmenaty.lifegame.domain.LocalDay]. */
    val day: Long,
    /** First local day on which to ask how it was; null = done asking. */
    val askFrom: Long?,
    val answer: String? = null,
) {
    companion object {
        const val GOOD = "GOOD"
        const val NOT_YET = "NOT_YET"
        const val MEH = "MEH"
    }
}
