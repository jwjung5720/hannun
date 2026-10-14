package app.hannun.core.domain.rules

import app.hannun.core.domain.TimeStamp
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.Progress
import app.hannun.core.domain.model.Rating
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate

/**
 * Mirrors the assertions of design/domain.test.cjs so the Kotlin rules are provably identical
 * to the HTML prototype that is the product baseline.
 */
class HtmlParityTest {
    private val date = LocalDate.parse("2026-10-07")
    private val now = Instant.parse("2026-10-07T00:00:00Z")
    private val card = CardId("takeout")

    private fun rate(
        previous: Progress?,
        rating: Rating,
        on: LocalDate = date,
    ) = ReviewScheduler.next(previous, rating, TimeStamp(now, on), card)

    @Test
    fun `left rating is due the next day`() {
        rate(null, Rating.AGAIN).dueDate shouldBe LocalDate.parse("2026-10-08")
    }

    @Test
    fun `right rating on a new card is due in three days`() {
        rate(null, Rating.GOT_IT).dueDate shouldBe LocalDate.parse("2026-10-10")
    }

    @Test
    fun `food category schedule 3 7 14 30 30`() {
        var progress: Progress? = null

        for (days in listOf(3L, 7L, 14L, 30L, 30L)) {
            progress = rate(progress, Rating.GOT_IT)
            progress.dueDate shouldBe date.plusDays(days)
        }
    }

    @Test
    fun `forgetting resets the streak`() {
        var progress: Progress? = null
        repeat(3) { progress = rate(progress, Rating.GOT_IT) }

        progress = rate(progress, Rating.AGAIN)

        progress.consecutiveKnown shouldBe 0
    }

    @Test
    fun `add days handles leap day`() {
        LocalDate.parse("2028-02-28").plusDays(1) shouldBe LocalDate.parse("2028-02-29")
    }
}
