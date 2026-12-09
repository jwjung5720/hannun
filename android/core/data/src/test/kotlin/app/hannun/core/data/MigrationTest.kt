package app.hannun.core.data

import android.database.sqlite.SQLiteDatabase
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.platform.app.InstrumentationRegistry
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.SessionId
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(ContractRunner::class)
@Config(sdk = [35])
class MigrationTest {
    private inline fun <T> LearningDatabase.use(block: (LearningDatabase) -> T): T =
        try {
            block(this)
        } finally {
            close()
        }

    private val context = RuntimeEnvironment.getApplication()

    // The helper's support driver compares names literally; use one absolute path on Windows too.
    private val name = context.getDatabasePath("migration.db").absolutePath

    @get:Rule
    val helper =
        MigrationTestHelper(
            InstrumentationRegistry.getInstrumentation(),
            LearningDatabase::class.java,
            emptyList(),
            FrameworkSQLiteOpenHelperFactory(),
        )

    @After
    fun clean() {
        context.deleteDatabase(name)
    }

    private fun createLegacy(version: Int) {
        helper.createDatabase(name, version).use { db ->
            db.execSQL("INSERT INTO card_progress VALUES ('c1', 2, '2026-10-17', 'GOT_IT', 1792195200000)")
            db.execSQL(
                "INSERT INTO session(session_id,pack_version,mode,category_filter,ordered_card_ids," +
                    "skipped_card_ids,status,started_at,completed_at) " +
                    "VALUES ('s1','base','TODAY','ALL','[\"c1\"]','[]','ACTIVE',1792195200000,NULL)",
            )
            db.execSQL(
                "INSERT INTO rating_event(event_id,session_id,card_id,rating,created_at) VALUES ('e1','s1','c1','GOT_IT',1792195200000)",
            )
            if (version < 3) db.execSQL("CREATE UNIQUE INDEX ux_rating_active ON rating_event(session_id, card_id) WHERE undone_at IS NULL")
            db.version = version
        }
    }

    @Test
    fun `MIG-10 v7 gallery keeps photos and OCR text and starts without line boxes`(): Unit =
        runBlocking {
            helper.createDatabase(name, 7).use { db ->
                db.execSQL("INSERT INTO gallery_photo VALUES ('a.jpg',100,'출구')")
                db.execSQL("INSERT INTO gallery_photo VALUES ('b.jpg',200,NULL)")
                db.execSQL("INSERT INTO discovery VALUES ('d1','exit',100,'HELPED',NULL,'a.jpg',NULL)")
            }
            helper.runMigrationsAndValidate(name, 8, true, LearningDatabase.MIGRATION_7_8).close()
            LearningDatabase.open(context, name).use { db ->
                RoomGalleryStore(db).all() shouldBe
                    listOf(
                        app.hannun.core.domain.model
                            .GalleryPhoto("b.jpg", java.time.Instant.ofEpochMilli(200)),
                        app.hannun.core.domain.model
                            .GalleryPhoto("a.jpg", java.time.Instant.ofEpochMilli(100), "출구"),
                    )
                RoomDiscoveryStore(db).all().size shouldBe 1
            }
        }

    @Test
    fun `MIG-09 v6 gallery imports each passport photo once and preserves training`(): Unit =
        runBlocking {
            helper.createDatabase(name, 6).use { db ->
                db.execSQL("INSERT INTO discovery VALUES ('d1','exit',100,'HELPED',NULL,'shared.jpg',NULL)")
                db.execSQL("INSERT INTO discovery VALUES ('d2','exit',200,'HELPED',NULL,'shared.jpg',NULL)")
                db.execSQL("INSERT INTO discovery VALUES ('d3','exit',300,'HELPED',NULL,NULL,NULL)")
                db.execSQL("INSERT INTO glance_trial VALUES ('g1','s1','exit',1000,1010,'exit',0)")
            }
            helper.runMigrationsAndValidate(name, 7, true, LearningDatabase.MIGRATION_6_7).close()
            LearningDatabase.open(context, name).use { db ->
                RoomGalleryStore(db).all().map { it.photo to it.capturedAt.toEpochMilli() } shouldBe listOf("shared.jpg" to 100L)
                RoomDiscoveryStore(db).all().size shouldBe 3
                RoomGlanceStore(db).trials().single().id shouldBe "g1"
            }
        }

    @Test
    fun `MIG-06 v1 v2 and v3 migrate to v4 with challenge schema and preserved learning`(): Unit =
        runBlocking {
            for (version in 1..3) {
                context.deleteDatabase(name)
                createLegacy(version)
                helper
                    .runMigrationsAndValidate(
                        name,
                        4,
                        true,
                        LearningDatabase.MIGRATION_1_2,
                        LearningDatabase.MIGRATION_2_3,
                        LearningDatabase.MIGRATION_3_4,
                    ).close()
                LearningDatabase.open(context, name).use { database ->
                    database.openHelper.writableDatabase.version shouldBe 8
                    RoomLearningStore(database).transaction { it.progress(CardId("c1"))?.consecutiveKnown } shouldBe 2
                    RoomLearningStore(database).transaction { it.events(SessionId("s1")).size } shouldBe 1
                    RoomChallengeStore(database).transaction { it.attempts("missing") } shouldBe emptyList()
                }
            }
        }

    @Test
    fun `MIG-07 v1 to v4 migrate to v5 with an empty passport and preserved challenges`(): Unit =
        runBlocking {
            for (version in 1..4) {
                context.deleteDatabase(name)
                createLegacy(version)
                if (version == 4) {
                    SQLiteDatabase.openDatabase(context.getDatabasePath(name).path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                        db.execSQL("INSERT INTO challenge_session VALUES ('cs','challenge-1','payment','[\"a\"]',0,0)")
                    }
                }
                helper
                    .runMigrationsAndValidate(
                        name,
                        5,
                        true,
                        LearningDatabase.MIGRATION_1_2,
                        LearningDatabase.MIGRATION_2_3,
                        LearningDatabase.MIGRATION_3_4,
                        LearningDatabase.MIGRATION_4_5,
                    ).close()
                LearningDatabase.open(context, name).use { database ->
                    RoomLearningStore(database).transaction { it.progress(CardId("c1"))?.consecutiveKnown } shouldBe 2
                    RoomDiscoveryStore(database).all() shouldBe emptyList()
                    if (version == 4) RoomChallengeStore(database).transaction { it.session("cs")?.lessonId } shouldBe "payment"
                }
            }
        }

    @Test
    fun `MIG-08 v5 migrates to v6 with empty glance history and preserved passport`(): Unit =
        runBlocking {
            createLegacy(1)
            helper
                .runMigrationsAndValidate(
                    name,
                    5,
                    true,
                    LearningDatabase.MIGRATION_1_2,
                    LearningDatabase.MIGRATION_2_3,
                    LearningDatabase.MIGRATION_3_4,
                    LearningDatabase.MIGRATION_4_5,
                ).use { db -> db.execSQL("INSERT INTO discovery VALUES ('d1','exit',0,'HELPED',NULL,NULL,NULL)") }
            helper.runMigrationsAndValidate(name, 6, true, LearningDatabase.MIGRATION_5_6).close()
            LearningDatabase.open(context, name).use { database ->
                RoomGlanceStore(database).trials() shouldBe emptyList()
                RoomDiscoveryStore(database).all().map { it.id } shouldBe listOf("d1")
                RoomLearningStore(database).transaction { it.progress(CardId("c1"))?.consecutiveKnown } shouldBe 2
            }
        }

    @Test
    fun `MIG-01 v1 to v2 preserves rows and validates exported schema`() {
        createLegacy(1)
        helper.runMigrationsAndValidate(name, 2, true, LearningDatabase.MIGRATION_1_2).use { db ->
            db.query("SELECT undoable_event_id FROM session").use {
                it.moveToFirst() shouldBe true
                it.isNull(0) shouldBe true
            }
        }
    }

    @Test
    fun `MIG-01 v2 to current preserves data and event order`(): Unit =
        runBlocking {
            createLegacy(2)
            helper.runMigrationsAndValidate(name, 3, true, LearningDatabase.MIGRATION_2_3).close()
            LearningDatabase.open(context, name).use { db ->
                RoomLearningStore(db).transaction {
                    it.progress(CardId("c1"))?.consecutiveKnown shouldBe 2
                    it.events(SessionId("s1")).map { event -> event.id.value } shouldBe listOf("e1")
                }
            }
        }

    @Test
    fun `MIG-02 chained v1 to current preserves session and progress`(): Unit =
        runBlocking {
            createLegacy(1)
            helper.runMigrationsAndValidate(name, 3, true, LearningDatabase.MIGRATION_1_2, LearningDatabase.MIGRATION_2_3).close()
            LearningDatabase.open(context, name).use { db ->
                RoomLearningStore(db).transaction {
                    it.session(SessionId("s1"))?.undoableEventId shouldBe null
                    it.progress(CardId("c1"))?.consecutiveKnown shouldBe 2
                    it.events(SessionId("s1")).size shouldBe 1
                }
            }
        }

    @Test
    fun `MIG-03 exported current schema opens with Room validation`(): Unit =
        runBlocking {
            createLegacy(3)
            LearningDatabase.open(context, name).use { db ->
                RoomLearningStore(db).transaction { it.allProgress().size } shouldBe 1
            }
        }

    @Test
    fun `missing migration refuses to open and preserves original rows`() {
        createLegacy(1)
        val path = context.getDatabasePath(name)
        SQLiteDatabase.openDatabase(path.path, null, SQLiteDatabase.OPEN_READWRITE).use { it.version = 99 }
        LearningDatabase.open(context, name).use { db ->
            runCatching { db.openHelper.writableDatabase }.isFailure shouldBe true
        }
        SQLiteDatabase.openDatabase(path.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            db.rawQuery("SELECT consecutive_known FROM card_progress", null).use {
                it.moveToFirst() shouldBe true
                it.getInt(0) shouldBe 2
            }
        }
    }

    @Test
    fun `production builder migrates legacy database and restores both partial indices`(): Unit =
        runBlocking {
            createLegacy(1)
            LearningDatabase.open(context, name).use { db ->
                val store = RoomLearningStore(db)
                store.transaction {
                    it.progress(CardId("c1"))?.consecutiveKnown shouldBe 2
                    it.events(SessionId("s1")).size shouldBe 1
                }
                val sql = db.openHelper.writableDatabase
                sql.version shouldBe 8
                sql.query("SELECT name FROM sqlite_master WHERE type='index' AND name IN ('ux_rating_active','ux_session_open')").use {
                    it.count shouldBe 2
                }
                runCatching {
                    store.transaction {
                        it.saveSession(
                            app.hannun.core.testing
                                .aSession("another"),
                        )
                    }
                }.exceptionOrNull().let { it is IllegalStateException } shouldBe true
                runCatching {
                    store.transaction {
                        it.saveEvent(
                            app.hannun.core.testing
                                .anEvent("another", SessionId("s1")),
                        )
                    }
                }.exceptionOrNull().let { it is IllegalStateException } shouldBe true
            }
        }
}
