package app.hannun.core.domain.rules

import app.hannun.core.domain.TimeStamp
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.Progress
import app.hannun.core.domain.model.Rating
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class ReviewSchedulerTest {
    private val card = CardId("restroom")
    private val today = LocalDate.parse("2026-10-14")
    private val now = Instant.parse("2026-10-14T03:00:00Z")

    private fun stampOn(date: LocalDate) = TimeStamp(now = now, today = date)

    private fun progress(
        known: Int,
        due: String = "2026-10-14",
        last: Rating = Rating.GOT_IT,
    ) = Progress(card, known, LocalDate.parse(due), last, Instant.parse("2026-10-01T00:00:00Z"))

    private fun next(
        previous: Progress?,
        rating: Rating,
        on: LocalDate = today,
    ) = ReviewScheduler.next(previous, rating, stampOn(on), card)

    @Test
    fun `DOM-01 AGAIN on a new card is due tomorrow with no streak`() {
        val result = next(null, Rating.AGAIN)

        result.consecutiveKnown shouldBe 0
        result.dueDate shouldBe LocalDate.parse("2026-10-15")
        result.lastRating shouldBe Rating.AGAIN
    }

    @Test
    fun `DOM-02 GOT_IT on a new card is due in 3 days`() {
        val result = next(null, Rating.GOT_IT)

        result.consecutiveKnown shouldBe 1
        result.dueDate shouldBe LocalDate.parse("2026-10-17")
    }

    @Test
    fun `DOM-03 second consecutive GOT_IT is due in 7 days`() {
        val result = next(progress(known = 1), Rating.GOT_IT)

        result.consecutiveKnown shouldBe 2
        result.dueDate shouldBe LocalDate.parse("2026-10-21")
    }

    @Test
    fun `DOM-04 third consecutive GOT_IT is due in 14 days`() {
        val result = next(progress(known = 2), Rating.GOT_IT)

        result.consecutiveKnown shouldBe 3
        result.dueDate shouldBe LocalDate.parse("2026-10-28")
    }

    @Test
    fun `DOM-05 fourth consecutive GOT_IT is due in 30 days`() {
        val result = next(progress(known = 3), Rating.GOT_IT)

        result.consecutiveKnown shouldBe 4
        result.dueDate shouldBe LocalDate.parse("2026-11-13")
    }

    @Test
    fun `DOM-06 streak keeps counting but the interval stays at 30 days`() {
        val result = next(progress(known = 4), Rating.GOT_IT)

        result.consecutiveKnown shouldBe 5
        result.dueDate shouldBe LocalDate.parse("2026-11-13")
    }

    @Test
    fun `DOM-07 AGAIN resets a long streak and the next GOT_IT starts over at 3 days`() {
        val forgotten = next(progress(known = 5), Rating.AGAIN)
        forgotten.consecutiveKnown shouldBe 0
        forgotten.dueDate shouldBe LocalDate.parse("2026-10-15")

        val relearned = next(forgotten, Rating.GOT_IT, on = LocalDate.parse("2026-10-15"))
        relearned.consecutiveKnown shouldBe 1
        relearned.dueDate shouldBe LocalDate.parse("2026-10-18")
    }

    @Test
    fun `DOM-08 due date crosses the year boundary`() {
        next(null, Rating.AGAIN, on = LocalDate.parse("2026-12-31")).dueDate shouldBe LocalDate.parse("2027-01-01")
    }

    @Test
    fun `DOM-09 due date lands on a leap day`() {
        next(null, Rating.AGAIN, on = LocalDate.parse("2028-02-28")).dueDate shouldBe LocalDate.parse("2028-02-29")
    }

    @Test
    fun `DOM-10 thirty days from late February crosses into March`() {
        next(progress(known = 3), Rating.GOT_IT, on = LocalDate.parse("2027-02-28")).dueDate shouldBe
            LocalDate.parse("2027-03-30")
    }

    @Test
    fun `DOM-11 the same instant produces different review days in different zones`() {
        val instant = Instant.parse("2026-10-14T20:00:00Z")
        val seoulDay = LocalDate.ofInstant(instant, ZoneId.of("Asia/Seoul"))
        val laDay = LocalDate.ofInstant(instant, ZoneId.of("America/Los_Angeles"))

        next(null, Rating.AGAIN, on = seoulDay).dueDate shouldBe LocalDate.parse("2026-10-16")
        next(null, Rating.AGAIN, on = laDay).dueDate shouldBe LocalDate.parse("2026-10-15")
    }

    @Test
    fun `DOM-12 a device date moved backwards does not break scheduling`() {
        val progressInTheFuture = progress(known = 2, due = "2026-11-01")

        val result = next(progressInTheFuture, Rating.GOT_IT, on = LocalDate.parse("2026-10-01"))

        result.consecutiveKnown shouldBe 3
        result.dueDate shouldBe LocalDate.parse("2026-10-15")
    }

    @Test
    fun `DOM-13 re-rating on the same day builds on the updated progress`() {
        val first = next(null, Rating.GOT_IT)
        val second = next(first, Rating.GOT_IT)

        second.consecutiveKnown shouldBe 2
        second.dueDate shouldBe LocalDate.parse("2026-10-21")
    }

    @Test
    fun `DOM-14 records the rating time and card id it was given`() {
        val result = next(null, Rating.GOT_IT)

        result.lastReviewedAt shouldBe now
        result.cardId shouldBe card
    }

    @Test
    fun `a stale future due date is replaced not extended`() {
        val future = progress(known = 1, due = "2027-01-01")

        next(future, Rating.GOT_IT).dueDate shouldBe LocalDate.parse("2026-10-21")
    }
}
