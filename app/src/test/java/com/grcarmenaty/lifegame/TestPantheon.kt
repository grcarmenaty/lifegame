package com.grcarmenaty.lifegame

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.grcarmenaty.lifegame.data.LifegameDatabase
import com.grcarmenaty.lifegame.data.RoomTransactor
import com.grcarmenaty.lifegame.data.entities.MajorQuest
import com.grcarmenaty.lifegame.data.entities.MinorQuest
import com.grcarmenaty.lifegame.domain.PantheonRepository
import com.grcarmenaty.lifegame.domain.UserPrefs
import com.grcarmenaty.lifegame.domain.VoicePreset
import com.grcarmenaty.lifegame.domain.attention.AttentionDecay
import com.grcarmenaty.lifegame.domain.dialogue.DialogueEngine
import com.grcarmenaty.lifegame.domain.dialogue.DialogueStateStore
import com.grcarmenaty.lifegame.domain.dialogue.lines.DialogueCorpus
import com.grcarmenaty.lifegame.domain.notify.NotificationPrefs
import java.util.Calendar

/** Plain app for Robolectric: no WorkManager, no real database. */
class BareApplication : Application()

/** The real repository, engine and corpus on an in-memory database, with a clock tests can move. */
class TestPantheon(start: Calendar = at(2026, 1, 12, 9)) : AutoCloseable {
    var now: Long = start.timeInMillis
    private val context: Context = ApplicationProvider.getApplicationContext()
    val db: LifegameDatabase = Room.inMemoryDatabaseBuilder(context, LifegameDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    private val clock = { now }
    val repo = PantheonRepository(
        db.daemonDao(), db.questDao(), db.boonDao(), db.dialogueDao(),
        sharedEngine, DialogueStateStore(db.dialogueDao(), clock), db.epicChapterDao(),
        AttentionDecay(db.daemonDao(), db.dialogueDao(), NotificationPrefs(context)) { true },
        db.personalDateDao(), UserPrefs(context), db.actLogDao(), db.boonClaimDao(), RoomTransactor(db), clock,
    )

    suspend fun summon(
        voice: VoicePreset = VoicePreset.ORACLE,
        theme: String? = null,
        minors: List<PantheonRepository.NewMinorSpec> = listOf(daily("Walk")),
        name: String = "Sibyl",
    ): Long = repo.summonDaemon(
        name, "my days", voice, "a slow coffee",
        listOf(PantheonRepository.NewMajorSpec("Keep walking", minors = minors)), theme,
    )

    suspend fun boon(daemonId: Long) = db.boonDao().getForDaemon(daemonId).first()

    suspend fun majors(daemonId: Long): List<MajorQuest> = db.questDao().getMajorsForDaemon(daemonId)
    suspend fun minors(daemonId: Long): List<MinorQuest> =
        majors(daemonId).flatMap { db.questDao().getMinorsForMajor(it.id) }
    suspend fun state(daemonId: Long) = db.dialogueDao().daemonState(daemonId)!!

    fun moveTo(daysLater: Int, hour: Int) {
        val c = Calendar.getInstance().apply { timeInMillis = now }
        c.add(Calendar.DAY_OF_MONTH, daysLater)
        c.set(Calendar.HOUR_OF_DAY, hour)
        now = c.timeInMillis
    }

    override fun close() = db.close()

    companion object {
        private val sharedEngine by lazy { DialogueEngine(DialogueCorpus.all) }

        fun daily(title: String, weight: Int = 1) = PantheonRepository.NewMinorSpec(
            title, cadence = MinorQuest.CADENCE_DAILY, weight = weight,
        )

        fun oneOff(title: String, weight: Int = 1) = PantheonRepository.NewMinorSpec(title, weight = weight)

        fun at(year: Int, month: Int, day: Int, hour: Int): Calendar =
            Calendar.getInstance().apply { clear(); set(year, month - 1, day, hour, 0, 0) }
    }
}
