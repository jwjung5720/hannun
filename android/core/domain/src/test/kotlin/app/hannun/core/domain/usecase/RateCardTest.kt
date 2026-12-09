package app.hannun.core.domain.usecase

import app.hannun.core.domain.CurrentTime
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.EventId
import app.hannun.core.domain.model.Rating
import app.hannun.core.domain.model.SessionId
import app.hannun.core.domain.model.SessionStatus
import app.hannun.core.domain.result.DomainResult
import app.hannun.core.testing.FaultInjectingLearningStore
import app.hannun.core.testing.InMemoryLearningStore
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import java.time.LocalDate

class RateCardTest {
    private fun <V, E> DomainResult<V, E>.ok(): V = (this as DomainResult.Ok).value

    private fun <V, E> DomainResult<V, E>.err(): E = (this as DomainResult.Err).error

    @Test
    fun `RAT-01 rating stores progress advances the cursor and counts`(): Unit =
        runBlocking {
            val f = LearningFixture()
            val session = f.startOk()
            val first = session.orderedCardIds.first()

            val outcome = f.rate(session.id, first, Rating.GOT_IT).ok()

            outcome.progress.consecutiveKnown shouldBe 1
            outcome.progress.dueDate shouldBe LocalDate.parse("2026-10-17")
            outcome.view.completedCount shouldBe 1
            outcome.view.gotItCount shouldBe 1
            outcome.view.cursorCard shouldBe session.orderedCardIds[1]
            f.store.transaction { it.progress(first) } shouldBe outcome.progress
        }

    @Test
    fun `RAT-02 rating the last card makes the session result pending`(): Unit =
        runBlocking {
            val f = LearningFixture(cardCount = 2)
            val session = f.startOk()

            f.rateCurrent(session.id, Rating.GOT_IT)
            val last = f.rate(session.id, f.cursorOf(session.id), Rating.AGAIN).ok()

            last.view.session.status shouldBe SessionStatus.RESULT_PENDING
            last.view.cursorCard shouldBe null
            last.view.remainingCount shouldBe 0
            last.view.againCount shouldBe 1
        }

    @Test
    fun `RAT-03 rating a result pending session is rejected and writes nothing`(): Unit =
        runBlocking {
            val f = LearningFixture(cardCount = 1)
            val session = f.startOk()
            f.rateCurrent(session.id, Rating.GOT_IT)
            val before = f.store.snapshot()

            val result = f.rate(session.id, session.orderedCardIds.first(), Rating.AGAIN)

            result.err() shouldBe RateError.SessionNotActive
            f.store.snapshot() shouldBe before
        }

    @Test
    fun `RAT-04 a stale expected card is rejected and writes nothing`(): Unit =
        runBlocking {
            val f = LearningFixture()
            val session = f.startOk()
            val before = f.store.snapshot()
            val notCurrent = session.orderedCardIds[2]

            val result = f.rate(session.id, notCurrent, Rating.GOT_IT)

            result.err() shouldBe RateError.CardMismatch(session.orderedCardIds.first())
            f.store.snapshot() shouldBe before
        }

    @Test
    fun `RAT-05 replaying the same event id is idempotent`(): Unit =
        runBlocking {
            val f = LearningFixture()
            val session = f.startOk()
            val card = session.orderedCardIds.first()
            val eventId = EventId("retry-me")

            val first = f.rate(session.id, card, Rating.GOT_IT, eventId).ok()
            val replay = f.rate(session.id, card, Rating.GOT_IT, eventId).ok()

            replay.progress shouldBe first.progress
            replay.view.completedCount shouldBe 1
            f.store.transaction { it.events(session.id) }.size shouldBe 1
        }

    @Test
    fun `replaying an event id that was already undone is rejected`(): Unit =
        runBlocking {
            val f = LearningFixture()
            val session = f.startOk()
            val card = session.orderedCardIds.first()
            val eventId = EventId("e1")
            f.rate(session.id, card, Rating.GOT_IT, eventId)
            f.undoRating(session.id)

            f.rate(session.id, card, Rating.GOT_IT, eventId).err() shouldBe RateError.DuplicateEvent
        }

    @Test
    fun `an unknown session is reported`(): Unit =
        runBlocking {
            val f = LearningFixture()

            f.rate(SessionId("nope"), CardId("c0"), Rating.GOT_IT).err() shouldBe RateError.SessionNotFound
        }

    @Test
    fun `RAT-06 a storage failure in the middle of a rating leaves nothing behind`(): Unit =
        runBlocking {
            val inner = InMemoryLearningStore()
            val f = LearningFixture(store = inner)
            val session = f.startOk()
            val before = inner.snapshot()
            val faulty = FaultInjectingLearningStore(inner)
            faulty.failOn = FaultInjectingLearningStore.Operation.SAVE_PROGRESS
            val rate = RateCard(faulty, CurrentTime(f.clock))

            val result =
                rate(RateCommand(session.id, session.orderedCardIds.first(), Rating.GOT_IT, EventId("boom")))

            result.err() shouldBe RateError.StorageFailure
            inner.snapshot() shouldBe before
        }

    @Test
    fun `RAT-15 two simultaneous ratings of the same card succeed exactly once`(): Unit =
        runBlocking {
            val f = LearningFixture()
            val session = f.startOk()
            val card = session.orderedCardIds.first()

            val results =
                List(2) { index ->
                    async { f.rate(session.id, card, Rating.GOT_IT, EventId("parallel-$index")) }
                }.awaitAll()

            results.count { it is DomainResult.Ok } shouldBe 1
            results.count { it is DomainResult.Err } shouldBe 1
            f.store.transaction { it.events(session.id) }.size shouldBe 1
        }

    private suspend fun LearningFixture.cursorOf(id: SessionId): CardId = (loadSession(id).ok()).cursorCard!!
}
