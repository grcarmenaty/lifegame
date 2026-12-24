package com.grcarmenaty.lifegame

import android.app.Application
import androidx.work.WorkManager
import com.grcarmenaty.lifegame.data.LifegameDatabase
import com.grcarmenaty.lifegame.data.RoomTransactor
import com.grcarmenaty.lifegame.domain.PantheonRepository
import com.grcarmenaty.lifegame.domain.UserPrefs
import com.grcarmenaty.lifegame.domain.dialogue.DialogueEngine
import com.grcarmenaty.lifegame.domain.dialogue.DialogueStateStore
import com.grcarmenaty.lifegame.domain.dialogue.lines.DialogueCorpus
import com.grcarmenaty.lifegame.domain.notify.NotificationChannels
import com.grcarmenaty.lifegame.domain.notify.NudgeScheduler

class LifegameApplication : Application() {

    private val database by lazy { LifegameDatabase.get(this) }

    val dialogueEngine: DialogueEngine by lazy { DialogueEngine(DialogueCorpus.all) }

    private val dialogueStateStore: DialogueStateStore by lazy {
        DialogueStateStore(database.dialogueDao())
    }

    private val userPrefs: UserPrefs by lazy { UserPrefs(this) }

    val repository: PantheonRepository by lazy {
        PantheonRepository(
            database.daemonDao(),
            database.questDao(),
            database.boonDao(),
            database.dialogueDao(),
            dialogueEngine,
            dialogueStateStore,
            database.epicChapterDao(),
            database.personalDateDao(),
            userPrefs,
            database.actLogDao(),
            database.boonClaimDao(),
            database.councilDao(),
            RoomTransactor(database),
        )
    }

    override fun onCreate() {
        super.onCreate()
        NotificationChannels.ensureCreated(this)
        NudgeScheduler.schedule(this)
        // Left over from before v0.1.0, when closeness decayed.
        WorkManager.getInstance(this).cancelUniqueWork("attention_decay")
    }
}
