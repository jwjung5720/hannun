package app.hannun.core.domain.usecase

import app.hannun.core.domain.CurrentTime
import app.hannun.core.domain.model.Category
import app.hannun.core.domain.model.CategoryFilter
import app.hannun.core.domain.model.Rating
import app.hannun.core.domain.model.SessionMode
import app.hannun.core.domain.rules.SessionPlanner
import app.hannun.core.testing.aCard
import app.hannun.core.testing.aProgress
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test

class GetHomeSummaryTest {
    @Test
    fun `today is capped at ten but review due includes every selected due card`(): Unit =
        runBlocking {
            val f = LearningFixture(cardCount = 15)
            f.store.transaction { tx -> f.cards.forEach { tx.saveProgress(aProgress(it.id.value)) } }
            val summary = GetHomeSummary(f.store, SessionPlanner(), CurrentTime(f.clock))(f.cards, CategoryFilter.All).valueOrNull()!!
            summary.todayCount shouldBe 10
            summary.reviewDue shouldBe 15
            summary.explored shouldBe 15
            summary.total shouldBe 15
            summary.coverMode shouldBe SessionMode.TODAY
        }

    @Test
    fun `category scopes learning and reviews while progress stays catalog wide`(): Unit =
        runBlocking {
            val cards = listOf(aCard("food", Category.FOOD), aCard("daily"), aCard("future", Category.FOOD))
            val f = LearningFixture(cards = cards)
            f.store.transaction { tx ->
                tx.saveProgress(aProgress("food"))
                tx.saveProgress(aProgress("daily"))
                tx.saveProgress(aProgress("future", dueDate = CurrentTime(f.clock).today().plusDays(3)))
                tx.saveProgress(aProgress("withdrawn"))
            }
            val summary =
                GetHomeSummary(
                    f.store,
                    SessionPlanner(),
                    CurrentTime(f.clock),
                )(cards + cards, CategoryFilter.Only(Category.FOOD)).valueOrNull()!!
            summary.todayCount shouldBe 1
            summary.reviewDue shouldBe 1
            summary.practiceCount shouldBe 2
            summary.explored shouldBe 3
            summary.total shouldBe 3
        }

    @Test
    fun `UI-28 all caught up selects practice and empty category stays empty`(): Unit =
        runBlocking {
            val f = LearningFixture(cardCount = 1)
            f.store.transaction { it.saveProgress(aProgress("c0", dueDate = CurrentTime(f.clock).today().plusDays(1))) }
            val query = GetHomeSummary(f.store, SessionPlanner(), CurrentTime(f.clock))
            val summary = query(f.cards, CategoryFilter.All).valueOrNull()!!
            summary.todayCount shouldBe 0
            summary.coverMode shouldBe SessionMode.PRACTICE
            summary.practiceCount shouldBe 1
            val empty = query(f.cards, CategoryFilter.Only(Category.SIGHTS)).valueOrNull()!!
            empty.practiceCount shouldBe 0
            empty.total shouldBe 1
        }

    @Test
    fun `resume counts derive from valid ratings and keep original category`(): Unit =
        runBlocking {
            val f = LearningFixture()
            val session = f.startOk()
            f.rateCurrent(session.id, Rating.GOT_IT)
            val summary =
                GetHomeSummary(
                    f.store,
                    SessionPlanner(),
                    CurrentTime(f.clock),
                )(f.cards, CategoryFilter.Only(Category.FOOD)).valueOrNull()!!
            val resume = requireNotNull(summary.resume)
            resume.session.id shouldBe session.id
            resume.completedCount shouldBe 1
            resume.plannedCount shouldBe 5
            resume.session.filter shouldBe CategoryFilter.All
        }
}
