package app.hannun.core.domain.usecase

import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.Category
import app.hannun.core.domain.model.CategoryFilter
import app.hannun.core.domain.model.Rating
import app.hannun.core.domain.model.SessionMode
import app.hannun.core.domain.model.SessionStatus
import app.hannun.core.domain.result.DomainResult
import app.hannun.core.testing.aCard
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test

class StartSessionTest {
    private fun <V, E> DomainResult<V, E>.ok(): V = (this as DomainResult.Ok).value

    private fun <V, E> DomainResult<V, E>.err(): E = (this as DomainResult.Err).error

    @Test
    fun `starts a session with at most ten planned cards in an active state`(): Unit =
        runBlocking {
            val f = LearningFixture(cardCount = 15)

            val session = f.start().ok()

            session.orderedCardIds.size shouldBe 10
            session.status shouldBe SessionStatus.ACTIVE
            session.packVersion shouldBe LearningFixture.PACK
            session.startedAt shouldBe f.clock.instant()
        }

    @Test
    fun `nothing to study creates no session`(): Unit =
        runBlocking {
            val f = LearningFixture(cardCount = 0)

            f.start().err() shouldBe StartError.NothingToStudy
            f.store.transaction { it.openSession() } shouldBe null
        }

    @Test
    fun `SES-15 a second session is refused while one is active`(): Unit =
        runBlocking {
            val f = LearningFixture()
            val first = f.start().ok()

            val result = f.start()

            result.err() shouldBe StartError.ActiveSessionExists(first.id)
            f
                .loadSession(first.id)
                .ok()
                .session.status shouldBe SessionStatus.ACTIVE
        }

    @Test
    fun `replacing abandons the old session and keeps its ratings`(): Unit =
        runBlocking {
            val f = LearningFixture()
            val first = f.start().ok()
            val rated = f.rateCurrent(first.id, Rating.GOT_IT)

            val second = f.start(replaceActive = true).ok()

            f
                .loadSession(first.id)
                .ok()
                .session.status shouldBe SessionStatus.ABANDONED
            f.store.transaction { it.progress(rated) }?.consecutiveKnown shouldBe 1
            second.status shouldBe SessionStatus.ACTIVE
            f.store.transaction { it.openSession() }?.id shouldBe second.id
        }

    @Test
    fun `a failed replace because nothing is available leaves the active session untouched`(): Unit =
        runBlocking {
            val f = LearningFixture()
            val first = f.start().ok()

            val result = f.start(replaceActive = true, cards = emptyList())

            result.err() shouldBe StartError.NothingToStudy
            f
                .loadSession(first.id)
                .ok()
                .session.status shouldBe SessionStatus.ACTIVE
        }

    @Test
    fun `starting after a result pending session completes it automatically`(): Unit =
        runBlocking {
            val f = LearningFixture(cardCount = 1)
            val first = f.start().ok()
            f.rateCurrent(first.id, Rating.GOT_IT)

            val practice = f.start(mode = SessionMode.PRACTICE).ok()

            f
                .loadSession(first.id)
                .ok()
                .session.status shouldBe SessionStatus.COMPLETED
            practice.status shouldBe SessionStatus.ACTIVE
        }

    @Test
    fun `the category filter limits the session`(): Unit =
        runBlocking {
            val cards = listOf(aCard("d1", Category.DAILY), aCard("f1", Category.FOOD), aCard("f2", Category.FOOD))
            val f = LearningFixture(cards = cards)

            val session = f.start(filter = CategoryFilter.Only(Category.FOOD)).ok()

            session.orderedCardIds.map { it.value }.sorted() shouldContainExactly listOf("f1", "f2")
        }

    @Test
    fun `practice missed signs uses exactly the requested cards`(): Unit =
        runBlocking {
            val f = LearningFixture(cardCount = 6)
            val requested = listOf(CardId("c4"), CardId("c1"))

            val session = f.start(mode = SessionMode.PRACTICE, requestedIds = requested).ok()

            session.orderedCardIds shouldContainExactly requested
        }

    @Test
    fun `the planned order is reproducible from the session id`(): Unit =
        runBlocking {
            val a = LearningFixture(cardCount = 20).start().ok()
            val b = LearningFixture(cardCount = 20).start().ok()

            a.orderedCardIds shouldContainExactly b.orderedCardIds
        }

    @Test
    fun `due reviews are placed before new cards using stored progress`(): Unit =
        runBlocking {
            val f = LearningFixture(cardCount = 4)
            val first = f.start().ok()
            val learned = f.rateCurrent(first.id, Rating.AGAIN)
            f.abandonSession(first.id)
            f.clock.advance(java.time.Duration.ofDays(1))

            val next = f.start().ok()

            next.orderedCardIds.first() shouldBe learned
        }

    @Test
    fun `R9 starting reports the result pending session it completed so completion is counted once`(): Unit =
        runBlocking {
            val f = LearningFixture(cardCount = 1)
            val first = f.start().ok()
            f.rateCurrent(first.id, Rating.GOT_IT)

            val outcome = f.startDetailed(mode = SessionMode.PRACTICE).ok()

            outcome.completedPrevious shouldBe first.id
            outcome.abandonedPrevious shouldBe null
            f.finalizeSession(first.id).ok().newlyCompleted shouldBe false
        }

    @Test
    fun `R9 replacing an active session reports it as abandoned`(): Unit =
        runBlocking {
            val f = LearningFixture()
            val first = f.start().ok()

            val outcome = f.startDetailed(replaceActive = true).ok()

            outcome.abandonedPrevious shouldBe first.id
            outcome.completedPrevious shouldBe null
        }

    @Test
    fun `R9 a fresh start reports no previous session`(): Unit =
        runBlocking {
            val outcome = LearningFixture().startDetailed().ok()

            outcome.completedPrevious shouldBe null
            outcome.abandonedPrevious shouldBe null
        }
}
