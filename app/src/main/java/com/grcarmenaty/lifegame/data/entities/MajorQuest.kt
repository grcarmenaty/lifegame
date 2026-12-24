package com.grcarmenaty.lifegame.data.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "major_quests",
    foreignKeys = [
        ForeignKey(
            entity = Daemon::class,
            parentColumns = ["id"],
            childColumns = ["daemonId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = Boon::class,
            parentColumns = ["id"],
            childColumns = ["wishBoonId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("daemonId"), Index("wishBoonId")],
)
data class MajorQuest(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val daemonId: Long,
    val title: String,
    val description: String? = null,
    val thresholdCount: Int,
    val progressCount: Int = 0,
    val completed: Boolean = false,
    val wishBoonId: Long? = null,
    val wishRewardCount: Int = 1,
    val createdAt: Long = System.currentTimeMillis(),
    /**
     * v0.0.14: when this major was picked from the pre-authored
     * [com.grcarmenaty.lifegame.domain.catalog.QuestCatalog], its stable
     * catalog id — used to look up its quest-specific completion
     * fragment for the apotheosis line. Null for user-authored majors,
     * which fall back to the daemon's voice/engine line.
     */
    val templateId: String? = null,
    /**
     * v0.0.15: user-edited completion phrase. When set, it replaces the
     * catalog fragment in the composed apotheosis line so editing a
     * quest's wording keeps its dialogue coherent. Null = use the
     * catalog fragment (templateId) or, for custom majors, none.
     */
    val fragmentOverride: String? = null,
    /** v0.0.19: when it was closed. Null while open, or closed before v12. */
    val closedAt: Long? = null,
    /**
     * v0.0.19: the closure bonus has been paid. Survives reopening, so
     * close → reopen → close can't be farmed for attention.
     */
    val closureRewarded: Boolean = false,
    // v0.0.20 — a major is a pact. It ripens with days of company (from
    // `act_log`) or when its milestone is done; `thresholdCount` and
    // `progressCount` are kept only for older backups.
    val ripenDays: Int = DEFAULT_RIPEN_DAYS,
    /** A one-off act whose completion ripens the pact on its own. */
    val milestoneMinorId: Long? = null,
    /** Company carried over from before v13, when it wasn't recorded. */
    val companyBase: Int = 0,
    /** Set while the user lets the pact rest; it asks for nothing. */
    val pausedAt: Long? = null,
) {
    /** Open and asking. */
    val isActive: Boolean get() = !completed && pausedAt == null

    companion object {
        const val DEFAULT_RIPEN_DAYS = 12
        val RIPEN_CHOICES = listOf(6, 12, 20)
    }
}
