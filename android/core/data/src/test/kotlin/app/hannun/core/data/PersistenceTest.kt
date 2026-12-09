package app.hannun.core.data

import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.EventId
import app.hannun.core.domain.model.SessionId
import app.hannun.core.testing.RecordingLogger
import app.hannun.core.testing.aProgress
import app.hannun.core.testing.aSession
import app.hannun.core.testing.anEvent
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.Instant

@RunWith(ContractRunner::class)
@Config(sdk = [35])
class PersistenceTest {
    private val context = RuntimeEnvironment.getApplication()
    private val databases = mutableListOf<LearningDatabase>()

    private fun open(name: String? = null): LearningDatabase = LearningDatabase.open(context, name).also { databases.add(it) }

    @After
    fun closeDatabases() {
        databases.forEach { it.close() }
        context.deleteDatabase("reopen.db")
    }

    @Test
    fun `REP-02 reopening preserves committed state and undo snapshot`(): Unit =
        runBlocking {
            val db = open("reopen.db")
            val store = RoomLearningStore(db)
            val session = aSession("s1", undoableEventId = "e1")
            val event = anEvent("e1", SessionId("s1"), previous = aProgress("c1"))
            store.transaction {
                it.saveSession(session)
                it.saveEvent(event)
                it.saveProgress(aProgress("c1", consecutiveKnown = 2))
            }
            runCatching {
                store.transaction {
                    it.deleteProgress(CardId("c1"))
                    error("interrupted")
                }
            }
            db.close()
            val reopened = RoomLearningStore(open("reopen.db"))
            reopened.transaction {
                it.session(session.id) shouldBe session
                it.event(event.id) shouldBe event
                it.progress(CardId("c1"))?.consecutiveKnown shouldBe 2
            }
        }

    @Test
    fun `REP-04 database rejects duplicate active events but permits undone history`(): Unit =
        runBlocking {
            val db = open()
            val store = RoomLearningStore(db)
            store.transaction {
                it.saveSession(aSession("s1"))
                it.saveEvent(anEvent("e1", SessionId("s1")))
            }
            val sql = db.openHelper.writableDatabase
            val duplicate =
                "INSERT INTO rating_event SELECT 'e2', session_id, card_id, rating, " +
                    "prev_consecutive_known, prev_due_date, prev_last_rating, prev_last_reviewed_at, " +
                    "created_at, undone_at, 2 FROM rating_event"
            runCatching { sql.execSQL(duplicate) }.isFailure shouldBe true
            store.transaction {
                it.saveEvent(anEvent("e1", SessionId("s1"), undoneAt = Instant.parse("2026-10-15T00:00:00Z")))
                it.saveEvent(anEvent("e2", SessionId("s1")))
            }
            store.transaction { it.events(SessionId("s1")).size } shouldBe 2
        }

    @Test
    fun `corrupt rows are skipped and logged without hiding healthy rows`(): Unit =
        runBlocking {
            val db = open()
            val logger = RecordingLogger()
            val store = RoomLearningStore(db, logger)
            store.transaction {
                it.saveProgress(aProgress("good"))
                it.saveProgress(aProgress("negative"))
                it.saveProgress(aProgress("date"))
                it.saveProgress(aProgress("enum"))
                it.saveSession(aSession("s1"))
                it.saveEvent(anEvent("e1", SessionId("s1")))
            }
            val sql = db.openHelper.writableDatabase
            sql.execSQL("UPDATE card_progress SET consecutive_known=-1 WHERE card_id='negative'")
            sql.execSQL("UPDATE card_progress SET due_date='broken' WHERE card_id='date'")
            sql.execSQL("UPDATE card_progress SET last_rating='UNKNOWN' WHERE card_id='enum'")
            sql.execSQL("UPDATE session SET ordered_card_ids='[]'")
            sql.execSQL("UPDATE rating_event SET prev_due_date='2026-10-01'")
            store.transaction {
                it.allProgress().keys shouldBe setOf(CardId("good"))
                it.openSession() shouldBe null
                it.event(EventId("e1")) shouldBe null
            }
            logger.entries.size shouldBe 5
        }

    @Test
    fun `REP-03 reset deletes all learning rows`(): Unit =
        runBlocking {
            val store = RoomLearningStore(open())
            store.transaction {
                it.saveSession(aSession("s1"))
                it.saveEvent(anEvent("e1", SessionId("s1")))
                it.saveProgress(aProgress("c1"))
            }
            store.resetProgress()
            store.transaction {
                it.allProgress() shouldBe emptyMap()
                it.session(SessionId("s1")) shouldBe null
                it.events(SessionId("s1")) shouldBe emptyList()
            }
        }

    @Test
    fun `REP-03 reset failure rolls back events sessions and progress together`(): Unit =
        runBlocking {
            val db = open()
            val store = RoomLearningStore(db)
            store.transaction {
                it.saveSession(aSession("s1"))
                it.saveEvent(anEvent("e1", SessionId("s1")))
                it.saveProgress(aProgress("c1"))
            }
            db.openHelper.writableDatabase.execSQL(
                "CREATE TRIGGER fail_reset BEFORE DELETE ON card_progress BEGIN SELECT RAISE(ABORT, 'failure'); END",
            )
            runCatching { store.resetProgress() }.isFailure shouldBe true
            store.transaction {
                it.progress(CardId("c1")) shouldBe aProgress("c1")
                it.session(SessionId("s1")) shouldBe aSession("s1")
                it.events(SessionId("s1")).size shouldBe 1
            }
        }
}
