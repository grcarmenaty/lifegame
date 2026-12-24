package com.grcarmenaty.lifegame.data.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/** What passes between the user and one daemon. */
@Serializable
@Entity(
    tableName = "daemon_state",
    foreignKeys = [
        ForeignKey(
            entity = Daemon::class,
            parentColumns = ["id"],
            childColumns = ["daemonId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
)
data class DaemonState(
    @PrimaryKey val daemonId: Long,
    val lastConversationAt: Long? = null,
    val firstConversationAt: Long? = null,
    val conversationsHad: Int = 0,
    /** Pacts closed ripe; with [pactsBase], the bond's second measure. */
    val majorsClosedTotal: Int = 0,
    val wishesSpentTotal: Int = 0,
    val notificationsEnabled: Boolean = true,
    val lastNudgeAt: Long? = null,
    // The greeting on screen, persisted so a process restart neither
    // changes it nor burns another line:
    val greetingText: String? = null,
    /** Local day + part of day + voice the greeting was picked for. */
    val greetingKey: String? = null,
    /** The minor a {quest} greeting names; it is re-picked once that closes. */
    val greetingMinorId: Long? = null,
    /** Which line it was, to re-check that what it says still holds. */
    val greetingLineId: String? = null,
    // v0.1.0 — the bond:
    /** Standing brought over from the old levels. */
    val bondDaysBase: Int = 0,
    val pactsBase: Int = 0,
    /** Highest [com.grcarmenaty.lifegame.domain.bond.BondStage] already celebrated. */
    val stageSeen: Int = 0,
    /** Kin only: a line the user wrote for the daemon to say. */
    val ownLine: String? = null,
    // v0.1.0 — coming and going, as local days:
    val lastVisitDay: Long? = null,
    /** Day of the visit before a long gap, while the return is unanswered. */
    val awaySince: Long? = null,
    /** Last answer that brought the daemon near again. */
    val nearSince: Long? = null,
    /** Day on which it asks for one small act only. */
    val lightOn: Long? = null,
)
