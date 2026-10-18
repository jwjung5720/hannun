package app.hannun.core.domain.usecase

import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.SessionStatus
import app.hannun.core.domain.result.DomainResult
import app.hannun.core.testing.FaultInjectingLearningStore
import app.hannun.core.testing.InMemoryLearningStore
import app.hannun.core.testing.aProgress
import app.hannun.core.testing.aSession
import app.hannun.core.testing.anEvent
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class ContentAvailabilityTest {
    @Test
    fun `CNT-19 loading skips only unavailable unrated cards and preserves evaluations and progress`(): Unit =
        runTest {
            val store = InMemoryLearningStore()
            val session = aSession(cardIds = listOf("a", "b", "c"), undoableEventId = "rated")
            val event = anEvent("rated", card = "a")
            val progress = aProgress("a")
            store.transaction {
                it.saveSession(session)
                it.saveEvent(event)
                it.saveProgress(progress)
            }
            val view = requireNotNull(LoadSession(store)(session.id, setOf(CardId("a"), CardId("c"))).valueOrNull())
            view.cursorCard shouldBe CardId("c")
            view.plannedCount shouldBe 2
            view.completedCount shouldBe 1
            view.session.skippedCardIds shouldBe setOf(CardId("b"))
            view.session.orderedCardIds shouldBe session.orderedCardIds
            view.session.undoableEventId shouldBe session.undoableEventId
            store.transaction { it.events(session.id) } shouldBe listOf(event)
            store.transaction { it.allProgress() } shouldBe mapOf(progress.cardId to progress)
        }

    @Test
    fun `withdrawal keeps historical ratings but revokes undo for a withdrawn last answer`(): Unit =
        runTest {
            val store = InMemoryLearningStore()
            val session = aSession(cardIds = listOf("a", "b", "c"), undoableEventId = "rated")
            val event = anEvent("rated", card = "a")
            store.transaction {
                it.saveSession(session)
                it.saveEvent(event)
            }
            val view = requireNotNull(LoadSession(store)(session.id, setOf(CardId("c"))).valueOrNull())
            view.session.skippedCardIds shouldBe setOf(CardId("b"))
            view.completedCount shouldBe 1
            view.session.undoableEventId shouldBe null
            store.transaction { it.events(session.id) } shouldBe listOf(event)
        }

    @Test
    fun `CNT-19 withdrawing every unrated card closes an unavailable session without a rating`(): Unit =
        runTest {
            val store = InMemoryLearningStore()
            val session = aSession(cardIds = listOf("a", "b"))
            store.transaction { it.saveSession(session) }
            val view = requireNotNull(LoadSession(store)(session.id, emptySet()).valueOrNull())
            view.session.status shouldBe SessionStatus.UNAVAILABLE
            view.plannedCount shouldBe 0
            view.completedCount shouldBe 0
            LoadSession(store).open(emptySet()).valueOrNull() shouldBe null
            store.transaction { it.events(session.id) } shouldBe emptyList()
        }

    @Test
    fun `resuming a partially withdrawn session uses the same skip rule and clears undo`(): Unit =
        runTest {
            val store = InMemoryLearningStore()
            val session = aSession(cardIds = listOf("a", "b", "c"), undoableEventId = "rated")
            store.transaction {
                it.saveSession(session)
                it.saveEvent(anEvent("rated", card = "a"))
            }
            val view = requireNotNull(ResumeSession(store)(session.id, setOf(CardId("a"), CardId("c"))).valueOrNull())
            view.cursorCard shouldBe CardId("c")
            view.session.skippedCardIds shouldBe setOf(CardId("b"))
            view.session.undoableEventId shouldBe null
        }

    @Test
    fun `availability reconciliation does not rewrite completed history`(): Unit =
        runTest {
            val store = InMemoryLearningStore()
            val session = aSession(cardIds = listOf("a"), status = SessionStatus.COMPLETED)
            store.transaction {
                it.saveSession(session)
                it.saveEvent(anEvent("rated", card = "a"))
            }
            val before = store.snapshot()
            LoadSession(store)(session.id, emptySet())
            store.snapshot() shouldBe before
        }

    @Test
    fun `a failed availability commit retains the original session instead of partially skipping`(): Unit =
        runTest {
            val store = InMemoryLearningStore()
            val session = aSession(cardIds = listOf("a", "b"))
            store.transaction { it.saveSession(session) }
            val before = store.snapshot()
            val faulty = FaultInjectingLearningStore(store).apply { failOn = FaultInjectingLearningStore.Operation.SAVE_SESSION }
            LoadSession(faulty)(session.id, setOf(CardId("a"))) shouldBe DomainResult.Err(LoadError.StorageFailure)
            store.snapshot() shouldBe before
        }
}
