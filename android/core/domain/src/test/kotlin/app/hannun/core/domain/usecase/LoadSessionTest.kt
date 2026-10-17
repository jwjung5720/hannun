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
    fun `resume rejects withdrawn cards before clearing undo or modifying stored progress`(): Unit =
        runBlocking {
            val f = LearningFixture()
            val session = f.startOk()
            f.rateCurrent(session.id, Rating.GOT_IT)
            val before = f.store.snapshot()
            f.resumeSession(session.id, availableCardIds = emptySet()) shouldBe DomainResult.Err(SessionError.CardsUnavailable)
            f.store.snapshot() shouldBe before
        }
}
