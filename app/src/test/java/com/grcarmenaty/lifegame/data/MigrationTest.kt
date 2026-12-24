package com.grcarmenaty.lifegame.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.grcarmenaty.lifegame.BareApplication
import com.grcarmenaty.lifegame.domain.bond.BondStage
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

/**
 * Builds a database exactly as an old version exported it, then lets
 * Room migrate and validate it against today's entities.
 */
@RunWith(AndroidJUnit4::class)
@Config(application = BareApplication::class)
class MigrationTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val schemas = File("schemas/com.grcarmenaty.lifegame.data.LifegameDatabase")

    private fun create(version: Int, fill: (SQLiteDatabase) -> Unit = {}): String {
        val name = "migration-$version.db"
        context.deleteDatabase(name)
        val file = context.getDatabasePath(name).apply { parentFile!!.mkdirs() }
        val schema = Json.parseToJsonElement(File(schemas, "$version.json").readText())
            .jsonObject["database"]!!.jsonObject
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            for (entity in schema["entities"]!!.jsonArray.map { it.jsonObject }) {
                val table = entity["tableName"]!!.jsonPrimitive.content
                fun run(sql: String) = db.execSQL(sql.replace("\${TABLE_NAME}", table))
                run(entity["createSql"]!!.jsonPrimitive.content)
                entity["indices"]?.jsonArray?.forEach { run(it.jsonObject["createSql"]!!.jsonPrimitive.content) }
            }
            schema["setupQueries"]!!.jsonArray.forEach { db.execSQL(it.jsonPrimitive.content) }
            fill(db)
            db.version = version
        }
        return name
    }

    private fun open(name: String) = Room.databaseBuilder(context, LifegameDatabase::class.java, name)
        .addMigrations(*ALL_MIGRATIONS)
        .allowMainThreadQueries()
        .build()

    @Test fun every_exported_version_migrates_to_the_current_schema() {
        for (version in 5..13) {
            open(create(version)).use { db ->
                assertEquals("from v$version", 14, db.openHelper.writableDatabase.version)
            }
        }
    }

    @Test fun v11_data_wakes_up() = runBlocking {
        val name = create(11) { db ->
            db.execSQL("INSERT INTO daemons (id, name, archetype, voicePreset, createdAt) VALUES (1,'Sibyl','my days','ORACLE',5), (2,'New','x','HERMIT',6)")
            db.execSQL("INSERT INTO major_quests (id, daemonId, title, thresholdCount, progressCount, completed, wishRewardCount, createdAt) VALUES (1,1,'Closed',3,3,1,1,5), (2,1,'Open',3,1,0,1,5)")
            for (id in 1..2) db.execSQL("INSERT INTO daemon_state (daemonId, conversationsHad, majorsClosedTotal, wishesSpentTotal, screenOpenCount, notificationsEnabled, attentionPoints, decayDisabled, minorsCompletedSinceAccrual, lastSeenLevel, lastDecayAmount) VALUES ($id,0,1,0,0,1,42,0,2,1,0)")
            db.execSQL("INSERT INTO line_seen (daemonId, lineId, lastPlayedAt, playCount) VALUES (1,'or_first_ever',900,70), (1,'or_monday',100,1)")
            db.execSQL("INSERT INTO cooldown_play (daemonId, cooldownGroup, surface, expiresAtPicks) VALUES (1,'or_greet','INLINE',3)")
        }
        open(name).use { db ->
            val state = db.dialogueDao().daemonState(1)!!
            assertEquals("level 2 becomes confidant", BondStage.CONFIDANT.ordinal, state.stageSeen)
            assertEquals(12 to 0, state.bondDaysBase to state.pactsBase)
            assertEquals("already introduced", 1, state.conversationsHad)
            assertEquals(100L, state.firstConversationAt)
            assertEquals("never spoke, still a stranger", 0, db.dialogueDao().daemonState(2)!!.conversationsHad)
            assertTrue("locked voices are freed", db.dialogueDao().allCooldowns().isEmpty())
            val (closed, open) = db.questDao().getMajorsForDaemon(1).partition { it.completed }
            assertTrue(closed.single().closureRewarded)
            assertNull(closed.single().closedAt)
            assertTrue(!open.single().closureRewarded)
            assertEquals("a third of the way stays a third", 4, open.single().companyBase)
            assertEquals("what was ready stays ready", 12, closed.single().companyBase)
        }
    }

    private inline fun <R> LifegameDatabase.use(block: (LifegameDatabase) -> R): R =
        try { block(this) } finally { close() }
}
