package app.hannun.core.domain.usecase

import app.hannun.core.domain.CurrentTime
import app.hannun.core.domain.model.Rating
import app.hannun.core.domain.model.SessionMode
import app.hannun.core.domain.result.DomainResult
import app.hannun.core.domain.rules.SessionPlanner
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class GetSessionResultTest {
    @Test
    fun `withdrawn cards remain in historical counts but never in another practice`(): Unit =
        runTest {
            val fixture = LearningFixture(cardCount = 1)
            val session = fixture.startOk()
            fixture.rateCurrent(session.id, Rating.AGAIN)
            val result = GetSessionResult(fixture.store, SessionPlanner(), CurrentTime(fixture.clock))
            val summary = (result(session.id, emptyList()) as DomainResult.Ok).value
            summary.view.againCount shouldBe 1
            summary.missedCardIds shouldBe emptyList()
            summary.nextCount shouldBe 0
        }

    @Test
    fun `result counts valid ratings and excludes skipped cards`(): Unit =
        runTest {
            val fixture = LearningFixture(cardCount = 3)
            val session = fixture.startOk()
            fixture.rateCurrent(session.id, Rating.AGAIN)
            fixture.rateCurrent(session.id, Rating.GOT_IT)
            val remaining = (fixture.loadSession(session.id) as DomainResult.Ok).value.cursorCard!!
            fixture.skipCard(session.id, remaining)
            val result = GetSessionResult(fixture.store, SessionPlanner(), CurrentTime(fixture.clock))
            val summary = (result(session.id, fixture.cards) as DomainResult.Ok).value
            summary.view.completedCount shouldBe 2
            summary.view.againCount shouldBe 1
            summary.view.gotItCount shouldBe 1
            summary.view.skippedCount shouldBe 1
            summary.nextCount shouldBe 1
        }

    @Test
    fun `an unfinished session cannot masquerade as a result`(): Unit =
        runTest {
            val fixture = LearningFixture()
            val session = fixture.startOk()
            val result = GetSessionResult(fixture.store, SessionPlanner(), CurrentTime(fixture.clock))
            result(session.id, fixture.cards) shouldBe DomainResult.Err(ResultError.NotReady)
        }

    @Test
    fun `practice again remains available after every sign was rated`(): Unit =
        runTest {
            val fixture = LearningFixture(cardCount = 1)
            val session = (fixture.start(SessionMode.PRACTICE) as DomainResult.Ok).value
            fixture.rateCurrent(session.id, Rating.GOT_IT)
            val result = GetSessionResult(fixture.store, SessionPlanner(), CurrentTime(fixture.clock))
            (result(session.id, fixture.cards) as DomainResult.Ok).value.nextCount shouldBe 1
        }
}
