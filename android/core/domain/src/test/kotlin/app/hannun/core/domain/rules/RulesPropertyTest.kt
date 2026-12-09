package app.hannun.core.domain.rules

import app.hannun.core.domain.TimeStamp
import app.hannun.core.domain.model.Card
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.Category
import app.hannun.core.domain.model.CategoryFilter
import app.hannun.core.domain.model.Progress
import app.hannun.core.domain.model.Rating
import app.hannun.core.domain.model.SessionMode
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.enum
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.long
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate

class RulesPropertyTest {
    private val today = LocalDate.parse("2026-10-14")
    private val now = Instant.parse("2026-10-14T00:00:00Z")
    private val card = CardId("c")

    @Test
    fun `I3 and I5 any rating sequence leaves the card due after today and AGAIN clears the streak`(): Unit =
        runBlocking {
            checkAll(500, Arb.list(Arb.enum<Rating>(), 1..30)) { ratings ->
                var progress: Progress? = null
                for (rating in ratings) {
                    val next = ReviewScheduler.next(progress, rating, TimeStamp(now, today), card)
                    (next.dueDate > today) shouldBe true
                    if (rating == Rating.AGAIN) next.consecutiveKnown shouldBe 0
                    progress = next
                }
            }
        }

    @Test
    fun `I6 consecutive GOT_IT never shortens the interval`(): Unit =
        runBlocking {
            checkAll(200, Arb.int(1..20)) { count ->
                var progress: Progress? = null
                var previousDue = today
                repeat(count) {
                    val next = ReviewScheduler.next(progress, Rating.GOT_IT, TimeStamp(now, today), card)
                    (next.dueDate >= previousDue) shouldBe true
                    previousDue = next.dueDate
                    progress = next
                }
            }
        }

    @Test
    fun `plans never contain duplicates exceed the limit or leave the category`(): Unit =
        runBlocking {
            val categories = Arb.list(Arb.enum<Category>(), 0..40)
            val offsets = Arb.list(Arb.int(-5..40), 0..40)
            val modes = Arb.enum<SessionMode>()
            checkAll(300, categories, offsets, modes, Arb.long()) { cats, offs, mode, seed ->
                val cards = cats.mapIndexed { i, c -> Card(CardId("c$i"), c) }
                val progress =
                    cards
                        .zip(offs)
                        .associate { (c, off) ->
                            c.id to Progress(c.id, 1, today.plusDays(off.toLong()), Rating.GOT_IT, now)
                        }
                val filter = CategoryFilter.Only(Category.FOOD)
                val plan = SessionPlanner().plan(PlanRequest(mode, filter, today, cards, progress, seed))

                plan.toSet().size shouldBe plan.size
                (plan.size <= 10) shouldBe true
                val byId = cards.associateBy { it.id }
                plan.all { byId.getValue(it).category == Category.FOOD } shouldBe true
            }
        }
}
