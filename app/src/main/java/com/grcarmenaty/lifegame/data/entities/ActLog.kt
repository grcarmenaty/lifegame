package com.grcarmenaty.lifegame.data.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/**
 * One row per completed act (v0.0.19). Append-only except for undo.
 *
 * Two jobs: it carries everything needed to reverse the completion
 * exactly, and it is the only record of *history* the app keeps.
 * `minor_quests` stores just the latest completion, so anything a
 * daemon may one day recall ("last month you…") has to be written here
 * as it happens; it can't be reconstructed later.
 *
 * [title] is a snapshot, and [majorId] / [minorId] carry no foreign key,
 * so history outlives the quests it came from.
 */
@Serializable
@Entity(
    tableName = "act_log",
    foreignKeys = [
        ForeignKey(
            entity = Daemon::class,
            parentColumns = ["id"],
            childColumns = ["daemonId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("daemonId"), Index("minorId")],
)
data class ActLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val daemonId: Long,
    val majorId: Long,
    val minorId: Long,
    val title: String,
    val weight: Int,
    val completedAt: Long,
    /** Local day of [completedAt]. */
    val day: Long = 0,
    /** Days of company it is worth, see [MinorQuest.companyWorth]. */
    val company: Int = 1,
    /** The minor's `lastCompletedAt` before this act; undo restores it. */
    val previousCompletedAt: Long? = null,
    /** The minor's window counter before this act; undo restores it. */
    val previousWindowCount: Int = 0,
    /** Refusals in a row before this act; undo restores them. */
    val previousDeclines: Int = 0,
    /** Unused since v0.0.20: wishes come from pacts, not acts. */
    val grantedBoonId: Long? = null,
)
