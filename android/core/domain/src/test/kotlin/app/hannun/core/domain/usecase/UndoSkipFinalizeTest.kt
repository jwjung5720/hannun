package app.hannun.core.domain.usecase

import app.hannun.core.domain.model.Rating
import app.hannun.core.domain.model.SessionId
import app.hannun.core.domain.model.SessionStatus
import app.hannun.core.domain.result.DomainResult
import app.hannun.core.testing.InMemoryLearningStore
import app.hannun.core.testing.aProgress
import app.hannun.core.testing.aSession
import app.hannun.core.testing.anEvent
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import java.time.LocalDate

class UndoSkipFinalizeTest {
    private fun <V, E> DomainResult<V, E>.ok(): V = (this as DomainResult.Ok).value

    private fun <V, E> DomainResult<V, E>.err(): E = (this as DomainResult.Err).error

    @Test
    fun `RAT-07 undo restores the previous progress`(): Unit =
        runBlocking {
            val f = LearningFixture()
            val session = f.startOk()
            val card = session.orderedCardIds.first()
            val first = f.rate(session.id, card, Rating.GOT_IT).ok()
            // Same card rated again in a later practice session would build on this progress; here we just undo.

            val undone = f.undoRating(session.id).ok()

            undone.restoredProgress shouldBe null
            f.store.transaction { it.progress(card) } shouldBe null
            undone.view.completedCount shouldBe 0
            undone.view.cursorCard shouldBe card
            first.progress.consecutiveKnown shouldBe 1
        }

    @Test
    fun `undoing a re-rating of an already learned card restores the older progress`(): Unit =
        runBlocking {
            val f = LearningFixture(cardCount = 1)
            val first = f.startOk()
            val card = first.orderedCardIds.first()
            val learned = f.rate(first.id, card, Rating.GOT_IT).ok().progress
            f.finalizeSession(first.id)
            f.clock.advance(java.time.Duration.ofDays(4))
            val second = (f.start(mode = app.hannun.core.domain.model.SessionMode.PRACTICE)).ok()

            f.rate(second.id, card, Rating.GOT_IT)
            val undone = f.undoRating(second.id).ok()

            undone.restoredProgress shouldBe learned
            f.store.transaction { it.progress(card) } shouldBe learned
        }

    @Test
    fun `RAT-08 undo from the result screen returns to an active session`(): Unit =
        runBlocking {
            val f = LearningFixture(cardCount = 1)
            val session = f.startOk()
            f.rateCurrent(session.id, Rating.GOT_IT)

            val undone = f.undoRating(session.id).ok()

            undone.view.session.status shouldBe SessionStatus.ACTIVE
            undone.view.cursorCard shouldBe session.orderedCardIds.first()
        }

    @Test
    fun `RAT-09 only the last rating can be undone`(): Unit =
        runBlocking {
            val f = LearningFixture()
            val session = f.startOk()
            f.rateCurrent(session.id, Rating.GOT_IT)
            f.rateCurrent(session.id, Rating.AGAIN)

            f.undoRating(session.id).ok()

            f.undoRating(session.id).err() shouldBe UndoError.NothingToUndo
            f.loadSession(session.id).ok().completedCount shouldBe 1
        }

    @Test
    fun `RAT-10 a completed session cannot be undone`(): Unit =
        runBlocking {
            val f = LearningFixture(cardCount = 1)
            val session = f.startOk()
            f.rateCurrent(session.id, Rating.GOT_IT)
            f.finalizeSession(session.id)

            f.undoRating(session.id).err() shouldBe UndoError.SessionNotActive
        }

    @Test
    fun `RAT-11 resuming clears the undo right`(): Unit =
        runBlocking {
            val f = LearningFixture()
            val session = f.startOk()
            f.rateCurrent(session.id, Rating.GOT_IT)

            f.resumeSession(session.id).ok()

            f.undoRating(session.id).err() shouldBe UndoError.NothingToUndo
        }

    @Test
    fun `RAT-12 undo then rating the other direction creates a single valid event`(): Unit =
        runBlocking {
            val f = LearningFixture()
            val session = f.startOk()
            val card = session.orderedCardIds.first()
            f.rate(session.id, card, Rating.GOT_IT)
            f.undoRating(session.id)

            val again = f.rate(session.id, card, Rating.AGAIN).ok()

            again.progress.consecutiveKnown shouldBe 0
            again.progress.dueDate shouldBe LocalDate.parse("2026-10-15")
            val events = f.store.transaction { it.events(session.id) }
            events.count { it.undoneAt == null } shouldBe 1
            events.size shouldBe 2
        }

    @Test
    fun `RAT-13 a skipped card is not counted and cannot be undone`(): Unit =
        runBlocking {
            val f = LearningFixture()
            val session = f.startOk()
            val skipped = session.orderedCardIds.first()

            val result = f.skipCard(session.id, skipped).ok()

            result.view.completedCount shouldBe 0
            result.view.plannedCount shouldBe session.orderedCardIds.size - 1
            result.view.cursorCard shouldBe session.orderedCardIds[1]
            f.undoRating(session.id).err() shouldBe UndoError.NothingToUndo
        }

    @Test
    fun `skipping the last card after some ratings leads to the result`(): Unit =
        runBlocking {
            val f = LearningFixture(cardCount = 2)
            val session = f.startOk()
            f.rateCurrent(session.id, Rating.GOT_IT)

            val result = f.skipCard(session.id, f.loadSession(session.id).ok().cursorCard!!).ok()

            result.view.session.status shouldBe SessionStatus.RESULT_PENDING
            result.view.skippedCount shouldBe 1
        }

    @Test
    fun `RAT-14 skipping every card without a rating makes the session unavailable`(): Unit =
        runBlocking {
            val f = LearningFixture(cardCount = 2)
            val session = f.startOk()
            f.skipCard(session.id, session.orderedCardIds[0])

            val result = f.skipCard(session.id, session.orderedCardIds[1]).ok()

            result.view.session.status shouldBe SessionStatus.UNAVAILABLE
            f.finalizeSession(session.id).err() shouldBe FinalizeError.NotFinishable
        }

    @Test
    fun `skip rejects a card that is not the current one`(): Unit =
        runBlocking {
            val f = LearningFixture()
            val session = f.startOk()

            f.skipCard(session.id, session.orderedCardIds[3]).err() shouldBe
                RateError.CardMismatch(session.orderedCardIds.first())
        }

    @Test
    fun `RAT-16 finalizing a result pending session completes it once`(): Unit =
        runBlocking {
            val f = LearningFixture(cardCount = 1)
            val session = f.startOk()
            f.rateCurrent(session.id, Rating.GOT_IT)
            f.clock.advance(java.time.Duration.ofMinutes(5))

            val first = f.finalizeSession(session.id).ok()
            val second = f.finalizeSession(session.id).ok()

            first.newlyCompleted shouldBe true
            first.session.status shouldBe SessionStatus.COMPLETED
            first.session.completedAt shouldBe f.clock.instant()
            second.newlyCompleted shouldBe false
        }

    @Test
    fun `RAT-17 undoing from the result and finishing again completes exactly once`(): Unit =
        runBlocking {
            val f = LearningFixture(cardCount = 1)
            val session = f.startOk()
            f.rateCurrent(session.id, Rating.GOT_IT)
            f.undoRating(session.id)
            f.rateCurrent(session.id, Rating.AGAIN)

            val done = f.finalizeSession(session.id).ok()

            done.newlyCompleted shouldBe true
            f.loadSession(session.id).ok().againCount shouldBe 1
            f.loadSession(session.id).ok().gotItCount shouldBe 0
        }

    @Test
    fun `finalizing an active session is rejected`(): Unit =
        runBlocking {
            val f = LearningFixture()
            val session = f.startOk()

            f.finalizeSession(session.id).err() shouldBe FinalizeError.NotFinishable
        }

    @Test
    fun `RAT-18 recovering after a restart completes a result pending session without undo`(): Unit =
        runBlocking {
            val f = LearningFixture(cardCount = 1)
            val session = f.startOk()
            f.rateCurrent(session.id, Rating.GOT_IT)

            f.recoverSessions()

            f
                .loadSession(session.id)
                .ok()
                .session.status shouldBe SessionStatus.COMPLETED
            f.undoRating(session.id).err() shouldBe UndoError.SessionNotActive
        }

    @Test
    fun `recovering keeps an active session but removes its undo right`(): Unit =
        runBlocking {
            val f = LearningFixture()
            val session = f.startOk()
            f.rateCurrent(session.id, Rating.GOT_IT)

            f.recoverSessions()

            f
                .loadSession(session.id)
                .ok()
                .session.status shouldBe SessionStatus.ACTIVE
            f.undoRating(session.id).err() shouldBe UndoError.NothingToUndo
        }

    @Test
    fun `abandoning marks an active session abandoned and keeps progress`(): Unit =
        runBlocking {
            val f = LearningFixture()
            val session = f.startOk()
            val card = f.rateCurrent(session.id, Rating.GOT_IT)

            f.abandonSession(session.id).ok()

            f
                .loadSession(session.id)
                .ok()
                .session.status shouldBe SessionStatus.ABANDONED
            f.store.transaction { it.progress(card) }?.consecutiveKnown shouldBe 1
        }

    @Test
    fun `R10 an undo pointer to another sessions event is ignored and nothing is touched`(): Unit =
        runBlocking {
            val store = InMemoryLearningStore()
            val foreign = anEvent("foreign", SessionId("old"), "c1")
            store.transaction {
                it.saveSession(
                    aSession("old", status = SessionStatus.COMPLETED),
                )
                it.saveEvent(foreign)
                it.saveProgress(aProgress("c1"))
                it.saveSession(aSession("live", undoableEventId = "foreign"))
            }
            val before = store.snapshot()
            val f = LearningFixture(store = store)

            val result = f.undoRating(SessionId("live"))

            result.err() shouldBe UndoError.NothingToUndo
            store.snapshot() shouldBe before
        }
}
