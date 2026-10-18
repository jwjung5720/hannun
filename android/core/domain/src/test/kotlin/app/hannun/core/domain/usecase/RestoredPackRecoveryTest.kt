package app.hannun.core.domain.usecase

import app.hannun.core.domain.CurrentTime
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.SessionStatus
import app.hannun.core.testing.FakeClock
import app.hannun.core.testing.InMemoryLearningStore
import app.hannun.core.testing.aProgress
import app.hannun.core.testing.aSession
import app.hannun.core.testing.anEvent
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class RestoredPackRecoveryTest {
    @Test
    fun `a restored session with a missing downloaded pack keeps ratings and progress but cannot resume unavailable media`(): Unit =
        runTest {
            val store = InMemoryLearningStore()
            val session = aSession(cardIds = listOf("a", "b")).copy(packVersion = "downloaded-2")
            val event = anEvent("rated", session.id, "a")
            store.transaction {
                it.saveSession(session.copy(undoableEventId = event.id))
                it.saveEvent(event)
                it.saveProgress(aProgress("a"))
            }
            val before = store.snapshot()
            RecoverSessions(store, CurrentTime(FakeClock()))(setOf("base-1"))
            val after = store.snapshot()
            after.events shouldBe before.events
            after.progress shouldBe before.progress
            after.sessions.getValue(session.id).status shouldBe SessionStatus.COMPLETED
            after.sessions.getValue(session.id).skippedCardIds shouldBe setOf(CardId("b"))
            after.sessions.getValue(session.id).orderedCardIds shouldBe session.orderedCardIds
            after.sessions.getValue(session.id).undoableEventId shouldBe null
        }

    @Test
    fun `a missing pack with no evaluations closes as unavailable without inventing progress`(): Unit =
        runTest {
            val store = InMemoryLearningStore()
            val session = aSession(cardIds = listOf("a")).copy(packVersion = "downloaded-2")
            store.transaction { it.saveSession(session) }
            RecoverSessions(store, CurrentTime(FakeClock()))(setOf("base-1"))
            store
                .snapshot()
                .sessions
                .getValue(session.id)
                .status shouldBe SessionStatus.UNAVAILABLE
            store.snapshot().events shouldBe emptyList()
            store.snapshot().progress shouldBe emptyMap()
        }
}
