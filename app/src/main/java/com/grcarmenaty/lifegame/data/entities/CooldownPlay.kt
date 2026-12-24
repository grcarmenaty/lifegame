package com.grcarmenaty.lifegame.data.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import kotlinx.serialization.Serializable

/**
 * `surface` is one of "INLINE", "SCREEN", "BOTH". The engine reads
 *   WHERE surface = ? OR surface = 'BOTH'
 * so a cross-surface cooldown blocks both consumers.
 */
@Serializable
@Entity(
    tableName = "cooldown_play",
    primaryKeys = ["daemonId", "cooldownGroup", "surface"],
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
data class CooldownPlay(
    val daemonId: Long,
    val cooldownGroup: String,
    val surface: String,
    /**
     * Wall-clock expiry (v0.0.19). Replaced a pick counter that nothing
     * ever decremented, which locked every group for life. Defaults to
     * 0 = already expired, so rows from older backups come back inert.
     */
    val expiresAt: Long = 0,
)
