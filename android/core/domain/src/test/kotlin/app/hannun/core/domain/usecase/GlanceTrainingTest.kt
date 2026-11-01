package app.hannun.core.domain.usecase

import app.hannun.core.domain.CurrentTime
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.GlanceTrial
import app.hannun.core.domain.rules.GlanceRules
import app.hannun.core.testing.InMemoryGlanceStore
import app.hannun.core.testing.aGlance
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class GlanceTrainingTest {
    private val store = InMemoryGlanceStore()
    private val time = CurrentTime(Clock.fixed(Instant.parse("2026-10-31T09:00:00Z"), ZoneOffset.UTC))
    private val training = GlanceTraining(store, time)
    private val cards = listOf("exit", "transfer", "takeout", "restroom", "subway").map(::CardId)

    private fun at(second: Int) = "2026-10-31T00:00:%02dZ".format(second)

    @Test
    fun `equal timestamp history produces the same level before and after reopening storage`() {
        val live = listOf(aGlance("z"), aGlance("a"), aGlance("m", choice = "takeout"))
        val reloaded = live.sortedBy { it.id }
        GlanceRules.level(live, CardId("exit")) shouldBe GlanceRules.level(reloaded, CardId("exit"))
    }

    @Test
    fun `two correct glances in a row shorten exposure and a miss lengthens it`() {
        GlanceRules.levels(emptyList()) shouldBe emptyMap()
        GlanceRules.level(emptyList(), CardId("exit")) shouldBe 1000
        val history =
            listOf(
                aGlance("1", at = at(1)),
                aGlance("2", at = at(2)),
                aGlance("3", at = at(3), exposure = 800),
                aGlance("4", at = at(4), exposure = 800),
            )
        GlanceRules.level(history.take(1), CardId("exit")) shouldBe 1000
        GlanceRules.level(history.take(2), CardId("exit")) shouldBe 800
        GlanceRules.level(history.take(3), CardId("exit")) shouldBe 800
        GlanceRules.level(history, CardId("exit")) shouldBe 640
        GlanceRules.level(history + aGlance("5", choice = "takeout", at = at(5), exposure = 640), CardId("exit")) shouldBe 800
        // A miss also restarts the run of correct answers.
        GlanceRules.level(
            listOf(aGlance("1", at = at(1)), aGlance("2", choice = "takeout", at = at(2)), aGlance("3", at = at(3), exposure = 1250)),
            CardId("exit"),
        ) shouldBe
            1250
    }

    @Test
    fun `levels stay within the measurable range and are tracked per card`() {
        val fast = (1..40).map { aGlance("e$it", at = at(it), exposure = 100) }
        GlanceRules.level(fast, CardId("exit")) shouldBe 100
        val slow = (1..20).map { aGlance("t$it", card = "transfer", choice = "exit", at = at(it), exposure = 2000) }
        GlanceRules.level(slow, CardId("transfer")) shouldBe 2000
        GlanceRules.levels(fast + slow) shouldBe mapOf(CardId("exit") to 100, CardId("transfer") to 2000)
    }

    @Test
    fun `a session plan practices the slowest cards first in a stable mixed order`() {
        val levels = mapOf(CardId("exit") to 400, CardId("transfer") to 1600)
        val plan = GlanceRules.plan(cards, levels, "s1", size = 4)
        plan.size shouldBe 4
        plan.distinct().size shouldBe 4
        plan.contains(CardId("transfer")) shouldBe true
        plan.contains(CardId("exit")) shouldBe false
        plan shouldBe GlanceRules.plan(cards.reversed(), levels, "s1", size = 4)
        GlanceRules.plan(cards.take(2), emptyMap(), "s1", size = 5).size shouldBe 5
        GlanceRules.plan(emptyList(), emptyMap(), "s1") shouldBe emptyList()
    }

    @Test
    fun `answer choices hold four distinct meanings including the card once`() {
        val first = GlanceRules.choices(CardId("exit"), cards, "s1-0")
        first.size shouldBe 4
        first.distinct().size shouldBe 4
        first.count { it == CardId("exit") } shouldBe 1
        first shouldBe GlanceRules.choices(CardId("exit"), cards.reversed(), "s1-0")
    }

    @Test
    fun `session stats summarize accuracy and mean exposure in time order`() {
        val history =
            listOf(
                aGlance("1", session = "a", at = at(1), exposure = 1000),
                aGlance("2", session = "a", choice = "takeout", at = at(2), exposure = 800),
                aGlance("3", session = "b", at = at(10), exposure = 500),
            )
        GlanceRules.sessions(history).map { Triple(it.sessionId, it.correct to it.trials, it.meanExposureMs) } shouldBe
            listOf(Triple("a", 1 to 2, 900), Triple("b", 1 to 1, 500))
    }

    @Test
    fun `answers are validated, timestamped and idempotent on retry`(): Unit =
        runBlocking {
            val answer = GlanceAnswer("t1", "s1", CardId("exit"), 1000, 1012, CardId("takeout"))
            training.record(answer, cards.toSet()).valueOrNull()!!.let {
                it.correct shouldBe false
                it.answeredAt shouldBe Instant.parse("2026-10-31T09:00:00Z")
            }
            training.record(answer, cards.toSet()).valueOrNull()!!.id shouldBe "t1"
            store.trials().size shouldBe 1
            training.record(answer.copy(id = "t2", cardId = CardId("busstop")), cards.toSet()).errorOrNull() shouldBe GlanceError.INVALID
            training.record(answer.copy(id = "t3", exposureMs = 50), cards.toSet()).errorOrNull() shouldBe GlanceError.INVALID
            training.record(answer.copy(id = "t4", choice = CardId("busstop")), cards.toSet()).errorOrNull() shouldBe GlanceError.INVALID
            store.failWrites = true
            training.record(answer.copy(id = "t5"), cards.toSet()).errorOrNull() shouldBe GlanceError.STORAGE
            store.failWrites = false
            training.history().valueOrNull()!!.map { it.id } shouldBe listOf("t1")
        }

    @Test
    fun `measured time is clamped into the stored range`(): Unit =
        runBlocking {
            training
                .record(GlanceAnswer("t1", "s1", CardId("exit"), 1000, 60_000, CardId("exit")), cards.toSet())
                .valueOrNull()!!
                .shownMs shouldBe GlanceTrial.GLANCE_MAX_SHOWN_MS
        }
}
