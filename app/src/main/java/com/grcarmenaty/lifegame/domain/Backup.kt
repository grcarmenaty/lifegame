package com.grcarmenaty.lifegame.domain

import com.grcarmenaty.lifegame.data.entities.ActLog
import com.grcarmenaty.lifegame.data.entities.Boon
import com.grcarmenaty.lifegame.data.entities.BoonClaim
import com.grcarmenaty.lifegame.data.entities.CooldownPlay
import com.grcarmenaty.lifegame.data.entities.CouncilRecord
import com.grcarmenaty.lifegame.data.entities.Daemon
import com.grcarmenaty.lifegame.data.entities.DaemonState
import com.grcarmenaty.lifegame.data.entities.EpicChapter
import com.grcarmenaty.lifegame.data.entities.LineSeen
import com.grcarmenaty.lifegame.data.entities.MajorQuest
import com.grcarmenaty.lifegame.data.entities.MinorQuest
import com.grcarmenaty.lifegame.data.entities.PersonalDate
import com.grcarmenaty.lifegame.domain.bond.BondStage
import com.grcarmenaty.lifegame.domain.bond.OldLevels
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

/**
 * Backup wire format. Versioned via [formatVersion] so future schema
 * shifts can refuse a too-old or too-new file with a clear error
 * instead of crashing the deserializer.
 *
 * The hierarchy mirrors the FK graph: daemons own boons + major quests,
 * majors own minor quests. IDs are preserved on import so wishBoonId
 * references survive a round-trip.
 *
 * **Format v2 (round 4, Skeptic): the relationship survives the
 * restore.** Dialogue state — `LineSeen`, `CooldownPlay`, `DaemonState`
 * — now travels with the backup. v1 backups still restore the
 * authored content; only the dialogue history starts empty.
 * "The play log IS the relationship" (Believer round 1).
 */
@Serializable
data class PantheonBackup(
    val formatVersion: Int = CURRENT_FORMAT_VERSION,
    val exportedAt: Long,
    val appVersion: String,
    val daemons: List<DaemonBackup>,
    // v2 additions — flat lists keyed by daemonId implicitly.
    val lineSeen: List<LineSeen> = emptyList(),
    val cooldownPlay: List<CooldownPlay> = emptyList(),
    val daemonState: List<DaemonState> = emptyList(),
    // v3 additions — epic chapters (DaemonState gained columns
    // automatically since it's @Serializable, defaulted on v2 import).
    val epicChapters: List<EpicChapter> = emptyList(),
    // v4 additions — user identity & calendar (v0.0.11). Year-agnostic
    // personal dates and a single birthday MM-DD. Both are user-
    // authored content; restored verbatim. Older backups deserialize
    // with empty defaults.
    val personalDates: List<PersonalDate> = emptyList(),
    val userBirthdayMonthDay: String? = null,
    // v5 addition (v0.0.19) — the history of completed acts.
    val actLog: List<ActLog> = emptyList(),
    // v6 addition (v0.0.20).
    val boonClaims: List<BoonClaim> = emptyList(),
    // v7 addition (v0.1.0).
    val councils: List<CouncilRecord> = emptyList(),
) {
    companion object {
        const val CURRENT_FORMAT_VERSION = 7
        const val MIN_SUPPORTED_FORMAT_VERSION = 1
    }
}

@Serializable
data class DaemonBackup(
    val daemon: Daemon,
    val boons: List<Boon>,
    val majorQuests: List<MajorBackup>,
)

@Serializable
data class MajorBackup(
    val major: MajorQuest,
    val minors: List<MinorQuest>,
)

/** Outcome of reading a backup before committing to it. */
sealed class BackupCheck {
    data class Readable(val backup: PantheonBackup) : BackupCheck()
    data class Unreadable(val message: String) : BackupCheck()
}

sealed class ImportResult {
    data class Success(val daemonCount: Int) : ImportResult()
    data class Error(val message: String) : ImportResult()
}

/**
 * Backups before v7 hold attention points where bonds are now. Levels
 * map one to one onto stages, taking the highest ever celebrated, so
 * nothing lost to the old decay stays lost. [raw] is the same file
 * undecoded, since the current classes no longer know those fields.
 */
internal fun PantheonBackup.withBondsFromLevels(raw: JsonElement): PantheonBackup {
    val old = raw.jsonObject["daemonState"]?.jsonArray.orEmpty().map { it.jsonObject }
        .associateBy { it.getValue("daemonId").jsonPrimitive.long }
    fun loggedCompany(daemonId: Long): Int =
        if (formatVersion < 6) 0
        else actLog.filter { it.daemonId == daemonId }.groupBy { it.day }.values.sumOf { day -> day.maxOf { it.company } }
    fun JsonObject.number(key: String) = this[key]?.jsonPrimitive?.intOrNull ?: 0
    return copy(
        daemonState = daemons.map { d ->
            val state = daemonState.firstOrNull { it.daemonId == d.daemon.id } ?: DaemonState(d.daemon.id)
            val before = old[d.daemon.id]
            val points = if (formatVersion < 3) OldLevels.pointsFrom(d.majorQuests.map { it.major })
                else before?.number("attentionPoints") ?: 0
            val stage = BondStage.of(maxOf(OldLevels.levelFor(points), before?.number("lastSeenLevel") ?: 0))
            state.copy(
                // Days already in the log are counted from there.
                bondDaysBase = (stage.days - loggedCompany(d.daemon.id)).coerceAtLeast(0),
                pactsBase = (stage.pacts - state.majorsClosedTotal).coerceAtLeast(0),
                stageSeen = stage.ordinal,
            )
        },
    )
}
