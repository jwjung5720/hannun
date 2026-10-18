package app.hannun.core.domain.usecase

import app.hannun.core.domain.CurrentTime
import app.hannun.core.domain.model.Card
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.Category
import app.hannun.core.domain.model.CategoryFilter
import app.hannun.core.domain.result.DomainResult
import app.hannun.core.domain.rules.SessionPlanner
import app.hannun.core.testing.FakeClock
import app.hannun.core.testing.InMemoryLearningStore
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class CategoryAvailabilityTest {
    @Test
    fun `CNT-22 available collections come from the whole published catalog regardless of the current filter`(): Unit =
        runTest {
            val cards = listOf(Card(CardId("daily"), Category.DAILY), Card(CardId("sights"), Category.SIGHTS))
            val summary = GetHomeSummary(InMemoryLearningStore(), SessionPlanner(), CurrentTime(FakeClock()))
            when (val result = summary(cards, CategoryFilter.Only(Category.DAILY))) {
                is DomainResult.Ok -> {
                    result.value.availableCategories shouldBe setOf(Category.DAILY, Category.SIGHTS)
                    result.value.practiceCount shouldBe 1
                }
                is DomainResult.Err -> error("Unexpected summary failure")
            }
        }
}
