package app.hannun.core.domain.usecase

import app.hannun.core.domain.model.Rating
import app.hannun.core.domain.port.LearningStore
import app.hannun.core.domain.port.LearningTransaction
import app.hannun.core.domain.result.DomainResult
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test

class LoadSessionTest {
    private object BrokenStore : LearningStore {
        override suspend fun <T> transaction(block: suspend (LearningTransaction) -> T): T = error("disk is gone")
    }

    @Test
    fun `R11 the open session query reports storage failure instead of throwing`(): Unit =
        runBlocking {
            LoadSession(BrokenStore).open() shouldBe DomainResult.Err(LoadError.StorageFailure)
        }

    @Test
    fun `the open session query returns the unfinished session or nothing`(): Unit =
        runBlocking {
            val f = LearningFixture()
            f.loadSession.open().valueOrNull() shouldBe null
            val session = f.startOk()
            f.rateCurrent(session.id, Rating.GOT_IT)

            val open = f.loadSession.open().valueOrNull()

            open?.session?.id shouldBe session.id
            open?.completedCount shouldBe 1
        }

    @Test
    fun `CNT-19 resuming a withdrawn remainder preserves evaluations and progress and reaches the result`(): Unit =
        runBlocking {
            val f = LearningFixture()
            val session = f.startOk()
            f.rateCurrent(session.id, Rating.GOT_IT)
            val before = f.store.snapshot()
            val view = requireNotNull(f.resumeSession(session.id, availableCardIds = emptySet()).valueOrNull())
            view.session.status shouldBe app.hannun.core.domain.model.SessionStatus.RESULT_PENDING
            view.completedCount shouldBe 1
            view.plannedCount shouldBe 1
            view.skippedCount shouldBe session.orderedCardIds.size - 1
            view.session.orderedCardIds shouldBe session.orderedCardIds
            view.session.undoableEventId shouldBe null
            f.store.snapshot().events shouldBe before.events
            f.store.snapshot().progress shouldBe before.progress
        }
}
