package app.hannun.core.domain.usecase

import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.Progress
import app.hannun.core.domain.model.Rating
import app.hannun.core.domain.model.SessionId
import app.hannun.core.domain.model.SessionStatus
import app.hannun.core.domain.result.DomainResult
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test

/** PROP-01 / PROP-02: invariants I1..I9 hold after any sequence of rate / undo / skip operations. */
class SessionPropertyTest {
    private suspend fun apply(
        f: LearningFixture,
        session: SessionId,
        op: Int,
    ) {
        val view = (f.loadSession(session) as DomainResult.Ok).value
        val cursor = view.cursorCard
        when (op) {
            0 -> cursor?.let { f.rate(session, it, Rating.GOT_IT) }
            1 -> cursor?.let { f.rate(session, it, Rating.AGAIN) }
            2 -> f.undoRating(session)
            else -> cursor?.let { f.skipCard(session, it) }
        }
    }

    private suspend fun assertInvariants(
        f: LearningFixture,
        session: SessionId,
    ) {
        val view = (f.loadSession(session) as DomainResult.Ok).value
        val events = f.store.transaction { it.events(session) }
        val valid = events.filter { it.isValid }
        val s = view.session

        // I1 counts derive from valid events
        view.completedCount shouldBe valid.size
        (view.gotItCount + view.againCount) shouldBe valid.size
        // I2 at most one valid event per card
        valid.map { it.cardId }.toSet().size shouldBe valid.size
        // I9 skipped cards belong to the plan and are disjoint from rated cards
        s.orderedCardIds.containsAll(s.skippedCardIds) shouldBe true
        s.skippedCardIds.intersect(valid.map { it.cardId }.toSet()).isEmpty() shouldBe true
        // planned = completed + remaining
        (view.completedCount + view.remainingCount) shouldBe view.plannedCount
        // I7 / status consistency
        when (s.status) {
            SessionStatus.ACTIVE -> (view.cursorCard != null) shouldBe true
            SessionStatus.RESULT_PENDING -> {
                view.remainingCount shouldBe 0
                (view.completedCount > 0) shouldBe true
            }
            SessionStatus.UNAVAILABLE -> {
                view.remainingCount shouldBe 0
                view.completedCount shouldBe 0
            }
            else -> Unit
        }
        // I8 a single open session
        val open =
            f.store
                .snapshot()
                .sessions.values
                .count { it.status.isOpen }
        (open <= 1) shouldBe true
        // Progress exists exactly for cards that have a valid event or were learned before
        valid.forEach { event -> (f.store.transaction { tx -> tx.progress(event.cardId) } != null) shouldBe true }
    }

    @Test
    fun `PROP-01 invariants hold after any sequence of operations`(): Unit =
        runBlocking {
            checkAll(150, Arb.list(Arb.int(0..3), 1..40)) { ops ->
                val f = LearningFixture(cardCount = 6)
                val session = f.startOk()
                for (op in ops) {
                    apply(f, session.id, op)
                    assertInvariants(f, session.id)
                }
            }
        }

    @Test
    fun `PROP-02 rating then undoing restores progress cursor and counts`(): Unit =
        runBlocking {
            checkAll(150, Arb.list(Arb.int(0..3), 0..20), Arb.int(0..1)) { prefix, direction ->
                val f = LearningFixture(cardCount = 6)
                val session = f.startOk()
                for (op in prefix) apply(f, session.id, op)
                val before = (f.loadSession(session.id) as DomainResult.Ok).value
                val cursor = before.cursorCard
                if (cursor != null && before.session.status == SessionStatus.ACTIVE) {
                    val progressBefore: Map<CardId, Progress> = f.store.snapshot().progress

                    f.rate(session.id, cursor, if (direction == 0) Rating.GOT_IT else Rating.AGAIN)
                    f.undoRating(session.id)

                    val after = (f.loadSession(session.id) as DomainResult.Ok).value
                    after.cursorCard shouldBe before.cursorCard
                    after.completedCount shouldBe before.completedCount
                    after.gotItCount shouldBe before.gotItCount
                    after.againCount shouldBe before.againCount
                    after.session.status shouldBe before.session.status
                    f.store.snapshot().progress shouldBe progressBefore
                }
            }
        }
}
