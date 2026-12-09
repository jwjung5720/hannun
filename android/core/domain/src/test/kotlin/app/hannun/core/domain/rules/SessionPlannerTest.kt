package app.hannun.core.domain.rules

import app.hannun.core.domain.model.Card
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.Category
import app.hannun.core.domain.model.CategoryFilter
import app.hannun.core.domain.model.Progress
import app.hannun.core.domain.model.Rating
import app.hannun.core.domain.model.SessionMode
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate

class SessionPlannerTest {
    private val today = LocalDate.parse("2026-10-14")
    private val planner = SessionPlanner()

    private fun card(
        id: String,
        category: Category = Category.DAILY,
    ) = Card(CardId(id), category)

    private fun cards(
        count: Int,
        category: Category = Category.DAILY,
        prefix: String = "c",
    ) = List(count) { card("$prefix${it.toString().padStart(2, '0')}", category) }

    private fun due(
        id: String,
        date: String,
    ) = CardId(id) to
        Progress(CardId(id), 1, LocalDate.parse(date), Rating.GOT_IT, Instant.parse("2026-10-01T00:00:00Z"))

    private fun plan(
        mode: SessionMode,
        cards: List<Card>,
        progress: Map<CardId, Progress> = emptyMap(),
        filter: CategoryFilter = CategoryFilter.All,
        seed: Long = 1L,
        requested: List<CardId>? = null,
        limit: Int = 10,
    ) = planner.plan(PlanRequest(mode, filter, today, cards, progress, seed, requested, limit))

    private fun ids(vararg values: String) = values.map(::CardId)

    @Test
    fun `SES-01 today puts due reviews before new cards and stops at ten`() {
        val all = cards(15)
        val progress = mapOf(due("c02", "2026-10-10"), due("c05", "2026-10-12"), due("c07", "2026-10-14"))

        val result = plan(SessionMode.TODAY, all, progress)

        result.size shouldBe 10
        result.take(3) shouldContainExactly ids("c02", "c05", "c07")
    }

    @Test
    fun `SES-02 reviews are ordered by oldest due date first`() {
        val all = cards(4)
        val progress = mapOf(due("c00", "2026-10-13"), due("c01", "2026-10-01"), due("c02", "2026-10-07"))

        plan(SessionMode.REVIEW, all, progress) shouldContainExactly ids("c01", "c02", "c00")
    }

    @Test
    fun `SES-03 reviews with the same due date are ordered by card id`() {
        val all = listOf(card("zeta"), card("alpha"), card("mid"))
        val progress = mapOf(due("zeta", "2026-10-10"), due("alpha", "2026-10-10"), due("mid", "2026-10-10"))

        plan(SessionMode.REVIEW, all, progress) shouldContainExactly ids("alpha", "mid", "zeta")
    }

    @Test
    fun `SES-04 category filter keeps other categories out`() {
        val all = cards(3, Category.DAILY, "d") + cards(3, Category.FOOD, "f")

        val result = plan(SessionMode.TODAY, all, filter = CategoryFilter.Only(Category.FOOD))

        result.map { it.value }.sorted() shouldContainExactly listOf("f00", "f01", "f02")
    }

    @Test
    fun `SES-05 fewer cards than the limit returns what exists`() {
        plan(SessionMode.TODAY, cards(4)).size shouldBe 4
    }

    @Test
    fun `SES-06 nothing available returns an empty plan`() {
        plan(SessionMode.TODAY, emptyList()).shouldBeEmpty()
        plan(SessionMode.REVIEW, cards(3)).shouldBeEmpty()
    }

    @Test
    fun `SES-07 review mode excludes new cards and cards not yet due`() {
        val all = cards(4)
        val progress = mapOf(due("c00", "2026-10-14"), due("c01", "2026-10-15"))

        plan(SessionMode.REVIEW, all, progress) shouldContainExactly ids("c00")
    }

    @Test
    fun `SES-08 practice mode lists the whole category in catalog order`() {
        val all = listOf(card("b"), card("a"), card("c", Category.FOOD))
        val progress = mapOf(due("a", "2027-01-01"))

        plan(SessionMode.PRACTICE, all, progress, CategoryFilter.Only(Category.DAILY)) shouldContainExactly
            ids("b", "a")
    }

    @Test
    fun `SES-09 requested ids are de-duplicated filtered to the category and capped`() {
        val all = cards(14, Category.DAILY) + card("food1", Category.FOOD)
        val requested =
            ids("c03", "c03", "missing", "food1", "c01", "c00", "c02", "c04", "c05", "c06", "c07", "c08", "c09", "c10")

        val result = plan(SessionMode.PRACTICE, all, requested = requested, filter = CategoryFilter.Only(Category.DAILY))

        result shouldContainExactly ids("c03", "c01", "c00", "c02", "c04", "c05", "c06", "c07", "c08", "c09")
    }

    @Test
    fun `SES-10 the same seed produces the same order of new cards`() {
        val all = cards(20)

        plan(SessionMode.TODAY, all, seed = 7L) shouldBe plan(SessionMode.TODAY, all, seed = 7L)
    }

    @Test
    fun `SES-11 a different seed reorders new cards`() {
        val all = cards(20)

        plan(SessionMode.TODAY, all, seed = 7L) shouldNotBe plan(SessionMode.TODAY, all, seed = 8L)
    }

    @Test
    fun `SES-13 the order of the input catalog does not change the plan`() {
        val all = cards(20)
        val progress = mapOf(due("c03", "2026-10-02"), due("c11", "2026-10-02"))

        plan(SessionMode.TODAY, all, progress, seed = 3L) shouldBe
            plan(SessionMode.TODAY, all.reversed(), progress, seed = 3L)
    }

    @Test
    fun `SES-14 duplicate catalog entries are planned once`() {
        val all = listOf(card("a"), card("a"), card("b"))

        plan(SessionMode.TODAY, all).sortedBy { it.value } shouldContainExactly ids("a", "b")
    }

    @Test
    fun `due today counts as due and tomorrow does not`() {
        val all = cards(3)
        val progress = mapOf(due("c00", "2026-10-14"), due("c01", "2026-10-15"))

        plan(SessionMode.TODAY, all, progress) shouldContainExactly ids("c00", "c02")
    }

    @Test
    fun `SES-15 a progress record whose card id differs from its key never leaks a foreign id`() {
        val all = listOf(card("a"), card("b"))
        val mismatched =
            mapOf(
                CardId("a") to
                    Progress(CardId("not-in-catalog"), 1, LocalDate.parse("2026-10-01"), Rating.GOT_IT, Instant.EPOCH),
            )

        val result = plan(SessionMode.REVIEW, all, mismatched)

        result shouldContainExactly ids("a")
    }

    @Test
    fun `progress for unknown cards is ignored`() {
        plan(SessionMode.REVIEW, cards(2), mapOf(due("ghost", "2026-10-01"))).shouldBeEmpty()
    }

    @Test
    fun `a custom limit is respected`() {
        plan(SessionMode.TODAY, cards(20), limit = 5).size shouldBe 5
    }

    @Test
    fun `a limit below one is rejected`() {
        var failed = false
        try {
            plan(SessionMode.TODAY, cards(2), limit = 0)
        } catch (_: IllegalArgumentException) {
            failed = true
        }

        failed shouldBe true
    }
}
