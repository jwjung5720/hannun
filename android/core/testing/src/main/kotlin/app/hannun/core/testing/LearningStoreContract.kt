package app.hannun.core.testing

import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.EventId
import app.hannun.core.domain.model.Rating
import app.hannun.core.domain.model.SessionId
import app.hannun.core.domain.model.SessionStatus
import app.hannun.core.domain.port.LearningStore
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate

/**
 * Behaviour every [LearningStore] adapter must have. The in-memory fake and the Room adapter run
 * this same suite, so use-case tests against the fake are valid evidence for production.
 */
abstract class LearningStoreContract {
    protected abstract fun createStore(): LearningStore

    @Test
    fun `a saved session can be read back`(): Unit =
        runBlocking {
            val store = createStore()
            val session = aSession("s1")

            store.transaction { it.saveSession(session) }

            store.transaction { it.session(SessionId("s1")) } shouldBe session
            store.transaction { it.session(SessionId("missing")) } shouldBe null
        }

    @Test
    fun `open session is the active or result pending one only`(): Unit =
        runBlocking {
            val store = createStore()
            store.transaction { it.saveSession(aSession("done", status = SessionStatus.COMPLETED)) }
            store.transaction { it.openSession() } shouldBe null

            store.transaction { it.saveSession(aSession("live", status = SessionStatus.RESULT_PENDING)) }

            store.transaction { it.openSession()?.id } shouldBe SessionId("live")
        }

    @Test
    fun `a second open session is rejected`(): Unit =
        runBlocking {
            val store = createStore()
            store.transaction { it.saveSession(aSession("a")) }

            val failure = runCatching { store.transaction { it.saveSession(aSession("b")) } }

            (failure.exceptionOrNull() is IllegalStateException) shouldBe true
            store.transaction { it.session(SessionId("b")) } shouldBe null
        }

    @Test
    fun `a session may be updated while it is the open one`(): Unit =
        runBlocking {
            val store = createStore()
            store.transaction { it.saveSession(aSession("a")) }

            store.transaction { it.saveSession(aSession("a", status = SessionStatus.RESULT_PENDING)) }

            store.transaction { it.session(SessionId("a"))?.status } shouldBe SessionStatus.RESULT_PENDING
        }

    @Test
    fun `progress can be saved replaced and deleted`(): Unit =
        runBlocking {
            val store = createStore()
            val first = aProgress("c1", consecutiveKnown = 1)
            val second = aProgress("c1", consecutiveKnown = 2, dueDate = LocalDate.parse("2026-11-01"))

            store.transaction { it.saveProgress(first) }
            store.transaction { it.progress(CardId("c1")) } shouldBe first
            store.transaction { it.saveProgress(second) }
            store.transaction { it.progress(CardId("c1")) } shouldBe second
            store.transaction { it.deleteProgress(CardId("c1")) }

            store.transaction { it.progress(CardId("c1")) } shouldBe null
            store.transaction { it.deleteProgress(CardId("never-saved")) }
        }

    @Test
    fun `all progress lists every card`(): Unit =
        runBlocking {
            val store = createStore()
            store.transaction {
                it.saveProgress(aProgress("a"))
                it.saveProgress(aProgress("b"))
            }

            store.transaction { it.allProgress().keys } shouldBe setOf(CardId("a"), CardId("b"))
        }

    @Test
    fun `events keep the order they were first saved including undone ones`(): Unit =
        runBlocking {
            val store = createStore()
            val s = SessionId("s1")
            store.transaction {
                it.saveSession(aSession("s1", status = SessionStatus.COMPLETED))
                it.saveSession(aSession("other", status = SessionStatus.COMPLETED))
                it.saveEvent(anEvent("e1", s, "c1"))
                it.saveEvent(anEvent("e2", s, "c2"))
                it.saveEvent(anEvent("e3", SessionId("other"), "c1"))
            }
            store.transaction { it.saveEvent(anEvent("e1", s, "c1", undoneAt = Instant.parse("2026-10-14T01:00:00Z"))) }

            val events = store.transaction { it.events(s) }

            events.map { it.id } shouldContainExactly listOf(EventId("e1"), EventId("e2"))
            events.first().isValid shouldBe false
        }

    @Test
    fun `an event can be looked up by id`(): Unit =
        runBlocking {
            val store = createStore()
            val event = anEvent("e1", SessionId("s1"), "c1", rating = Rating.AGAIN)
            store.transaction { it.saveSession(aSession("s1")) }
            store.transaction { it.saveEvent(event) }

            store.transaction { it.event(EventId("e1")) } shouldBe event
            store.transaction { it.event(EventId("none")) } shouldBe null
        }

    @Test
    fun `a second valid event for the same session and card is rejected`(): Unit =
        runBlocking {
            val store = createStore()
            val s = SessionId("s1")
            store.transaction { it.saveSession(aSession("s1")) }
            store.transaction { it.saveEvent(anEvent("e1", s, "c1")) }

            val failure = runCatching { store.transaction { it.saveEvent(anEvent("e2", s, "c1")) } }

            (failure.exceptionOrNull() is IllegalStateException) shouldBe true
            store.transaction { it.events(s).size } shouldBe 1
        }

    @Test
    fun `an undone event does not block a new valid event for the same card`(): Unit =
        runBlocking {
            val store = createStore()
            val s = SessionId("s1")
            store.transaction { it.saveSession(aSession("s1")) }
            store.transaction { it.saveEvent(anEvent("e1", s, "c1", undoneAt = Instant.parse("2026-10-14T01:00:00Z"))) }

            store.transaction { it.saveEvent(anEvent("e2", s, "c1")) }

            store.transaction { it.events(s).size } shouldBe 2
        }

    @Test
    fun `the same card may be rated in different sessions`(): Unit =
        runBlocking {
            val store = createStore()
            store.transaction {
                it.saveSession(aSession("s1", status = SessionStatus.COMPLETED))
                it.saveSession(aSession("s2", status = SessionStatus.COMPLETED))
            }
            store.transaction { it.saveEvent(anEvent("e1", SessionId("s1"), "c1")) }

            store.transaction { it.saveEvent(anEvent("e2", SessionId("s2"), "c1")) }

            store.transaction { it.event(EventId("e2")) }?.sessionId shouldBe SessionId("s2")
        }

    @Test
    fun `an exception rolls back every write of the transaction`(): Unit =
        runBlocking {
            val store = createStore()
            store.transaction { it.saveProgress(aProgress("keep")) }

            val failure =
                runCatching {
                    store.transaction { tx ->
                        tx.saveSession(aSession("s1"))
                        tx.saveEvent(anEvent("e1", SessionId("s1"), "c1"))
                        tx.saveProgress(aProgress("c1"))
                        tx.deleteProgress(CardId("keep"))
                        error("boom")
                    }
                }

            (failure.exceptionOrNull() is IllegalStateException) shouldBe true
            store.transaction { it.session(SessionId("s1")) } shouldBe null
            store.transaction { it.event(EventId("e1")) } shouldBe null
            store.transaction { it.progress(CardId("c1")) } shouldBe null
            store.transaction { it.progress(CardId("keep")) } shouldBe aProgress("keep")
        }

    @Test
    fun `reads inside a transaction see its own writes`(): Unit =
        runBlocking {
            val store = createStore()

            val seen =
                store.transaction { tx ->
                    tx.saveProgress(aProgress("c1", consecutiveKnown = 3))
                    tx.progress(CardId("c1"))?.consecutiveKnown
                }

            seen shouldBe 3
        }

    @Test
    fun `concurrent transactions are serialized so no update is lost`(): Unit =
        runBlocking {
            val store = createStore()
            store.transaction { it.saveProgress(aProgress("counter", consecutiveKnown = 0)) }

            List(50) {
                async {
                    store.transaction { tx ->
                        val current = tx.progress(CardId("counter"))!!
                        tx.saveProgress(current.copy(consecutiveKnown = current.consecutiveKnown + 1))
                    }
                }
            }.awaitAll()

            store.transaction { it.progress(CardId("counter"))?.consecutiveKnown } shouldBe 50
        }
}
