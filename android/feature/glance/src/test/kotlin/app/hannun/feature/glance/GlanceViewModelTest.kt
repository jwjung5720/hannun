package app.hannun.feature.glance

import app.hannun.core.domain.CurrentTime
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.CardTranslation
import app.hannun.core.domain.model.Category
import app.hannun.core.domain.model.ContentCard
import app.hannun.core.domain.model.FocusRegion
import app.hannun.core.domain.model.LocalizedCard
import app.hannun.core.domain.model.LocalizedContent
import app.hannun.core.domain.model.PublicationStatus
import app.hannun.core.domain.port.ContentRepository
import app.hannun.core.domain.usecase.GlanceTraining
import app.hannun.core.testing.InMemoryGlanceStore
import app.hannun.core.testing.SequentialIdGenerator
import app.hannun.core.testing.aGlance
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class GlanceViewModelTest {
    private val store = InMemoryGlanceStore()
    private val time = CurrentTime(Clock.fixed(Instant.parse("2026-10-31T09:00:00Z"), ZoneOffset.UTC))
    private val content = GlanceContent()

    private fun TestScope.model(size: Int = 4) =
        GlanceViewModel(GlanceTraining(store, time), content, SequentialIdGenerator("g"), AppLanguage.EN, this, size).also { runCurrent() }

    private fun TestScope.go(
        model: GlanceViewModel,
        vararg intents: GlanceIntent,
    ) = intents.forEach {
        model.accept(it)
        runCurrent()
    }

    /** Plays one round to its verdict, answering correctly or with another choice. */
    private fun TestScope.answer(
        model: GlanceViewModel,
        correct: Boolean,
        shownMs: Int = 990,
    ) {
        go(model, GlanceIntent.Shown, GlanceIntent.Hidden(shownMs))
        val target =
            model.state.value.round!!
                .stimulus.cardId
        val pick =
            if (correct) {
                target
            } else {
                model.state.value.choices
                    .first { it.id != target }
                    .id
            }
        go(model, GlanceIntent.Choose(pick))
    }

    @Test
    fun `a failed content load can recover without retaining the error`(): Unit =
        runTest {
            content.failReads = true
            val model = model()
            model.state.value.error shouldBe GlanceError.CONTENT
            content.failReads = false
            go(model, GlanceIntent.Retry)
            model.state.value.error shouldBe null
            model.state.value.available shouldBe true
            go(model, GlanceIntent.Start)
            answer(model, correct = true)
            model.state.value.phase shouldBe GlancePhase.FEEDBACK
        }

    @Test
    fun `background callbacks cannot finish an interrupted exposure`(): Unit =
        runTest {
            val model = model()
            go(model, GlanceIntent.Start, GlanceIntent.Shown, GlanceIntent.Interrupted)
            go(model, GlanceIntent.Shown, GlanceIntent.Hidden(1000))
            (model.state.value.phase == GlancePhase.CHOOSING) shouldBe false
            store.trials() shouldBe emptyList()
        }

    @Test
    fun `a late language read cannot replace choices in the current language`(): Unit =
        runTest {
            val model = model()
            go(model, GlanceIntent.Start, GlanceIntent.Shown, GlanceIntent.Hidden(1000))
            val gate = CompletableDeferred<Unit>()
            content.beforeRead = { if (it == AppLanguage.JA) gate.await() }
            model.updateLanguage(AppLanguage.JA)
            runCurrent()
            model.updateLanguage(AppLanguage.EN)
            runCurrent()
            gate.complete(Unit)
            runCurrent()
            model.state.value.choices
                .all { it.language == AppLanguage.EN } shouldBe true
        }

    @Test
    fun `intro offers training only with enough signs for four choices`(): Unit =
        runTest {
            store.insert(aGlance("old", session = "past"))
            val model = model()
            model.state.value.available shouldBe true
            model.state.value.phase shouldBe GlancePhase.INTRO
            model.state.value.sessions
                .map { it.sessionId } shouldBe listOf("past")
            content.cards = content.cards.take(3)
            val few = model()
            few.state.value.available shouldBe false
            go(few, GlanceIntent.Start)
            few.state.value.phase shouldBe GlancePhase.INTRO
        }

    @Test
    fun `a round waits for the drawn image and shows no meanings until masked`(): Unit =
        runTest {
            val model = model()
            go(model, GlanceIntent.Start)
            val state = model.state.value
            state.phase shouldBe GlancePhase.LOADING
            state.round!!.index shouldBe 0
            state.round.total shouldBe 4
            state.round.exposureMs shouldBe 1000
            state.choices shouldBe emptyList()
            go(model, GlanceIntent.Hidden(500))
            model.state.value.phase shouldBe GlancePhase.LOADING
            go(model, GlanceIntent.Shown)
            model.state.value.phase shouldBe GlancePhase.SHOWING
            model.state.value.choices shouldBe emptyList()
            go(model, GlanceIntent.Hidden(1004))
            model.state.value.phase shouldBe GlancePhase.CHOOSING
            model.state.value.choices.size shouldBe 4
            model.state.value.choices
                .count {
                    it.id ==
                        model.state.value.round!!
                            .stimulus.cardId
                } shouldBe 1
        }

    @Test
    fun `an answer is saved once with the measured time and then reveals the meaning`(): Unit =
        runTest {
            val model = model()
            go(model, GlanceIntent.Start)
            answer(model, correct = false, shownMs = 1017)
            val verdict = model.state.value.verdict!!
            verdict.correct shouldBe false
            verdict.shownMs shouldBe 1017
            verdict.nextExposureMs shouldBe 1250
            model.state.value.phase shouldBe GlancePhase.FEEDBACK
            go(
                model,
                GlanceIntent.Choose(
                    model.state.value.round!!
                        .stimulus.cardId,
                ),
            )
            store.trials().single().let {
                it.shownMs shouldBe 1017
                it.correct shouldBe false
                it.exposureMs shouldBe 1000
            }
        }

    @Test
    fun `leaving during the exposure shows the same sign again without recording`(): Unit =
        runTest {
            val model = model()
            go(model, GlanceIntent.Start, GlanceIntent.Shown, GlanceIntent.Interrupted)
            model.state.value.phase shouldBe GlancePhase.PAUSED
            model.state.value.round!!
                .index shouldBe 0
            go(model, GlanceIntent.Interrupted)
            store.trials() shouldBe emptyList()
            go(model, GlanceIntent.Resumed)
            model.state.value.phase shouldBe GlancePhase.LOADING
            go(model, GlanceIntent.Shown, GlanceIntent.Hidden(1000), GlanceIntent.Interrupted)
            model.state.value.phase shouldBe GlancePhase.CHOOSING
        }

    @Test
    fun `a session ends in a summary of accuracy and exposure change`(): Unit =
        runTest {
            val model = model(size = 4)
            go(model, GlanceIntent.Start)
            repeat(4) {
                answer(model, correct = true)
                go(model, GlanceIntent.Next)
            }
            model.state.value.phase shouldBe GlancePhase.SUMMARY
            val summary = model.state.value.summary!!
            summary.correct shouldBe 4
            summary.total shouldBe 4
            summary.beforeMs shouldBe 1000
            store.trials().size shouldBe 4
            store
                .trials()
                .map { it.sessionId }
                .distinct()
                .size shouldBe 1
            model.state.value.sessions.size shouldBe 1
            go(model, GlanceIntent.Restart)
            model.state.value.phase shouldBe GlancePhase.INTRO
        }

    @Test
    fun `exposure adapts within a session when a card returns`(): Unit =
        runTest {
            content.cards = content.cards.take(4)
            val model = model(size = 8)
            go(model, GlanceIntent.Start)
            val seen = mutableMapOf<CardId, MutableList<Int>>()
            repeat(8) {
                val round = model.state.value.round!!
                seen.getOrPut(round.stimulus.cardId) { mutableListOf() } += round.exposureMs
                answer(model, correct = true)
                go(model, GlanceIntent.Next)
            }
            seen.values.forEach { it shouldBe listOf(1000, 1000) }
            model.state.value.summary!!
                .afterMs shouldBe 800
        }

    @Test
    fun `a failed save keeps the choice step and retry records exactly once`(): Unit =
        runTest {
            val model = model()
            go(model, GlanceIntent.Start, GlanceIntent.Shown, GlanceIntent.Hidden(1000))
            val target =
                model.state.value.round!!
                    .stimulus.cardId
            store.failWrites = true
            go(model, GlanceIntent.Choose(target))
            model.state.value.error shouldBe GlanceError.STORAGE
            model.state.value.phase shouldBe GlancePhase.CHOOSING
            go(
                model,
                GlanceIntent.Choose(
                    model.state.value.choices
                        .first { it.id != target }
                        .id,
                ),
            )
            store.failWrites = false
            go(model, GlanceIntent.Retry)
            store.trials().single().correct shouldBe true
            model.state.value.phase shouldBe GlancePhase.FEEDBACK
        }

    @Test
    fun `language change relabels choices and the revealed meaning`(): Unit =
        runTest {
            val model = model()
            go(model, GlanceIntent.Start, GlanceIntent.Shown, GlanceIntent.Hidden(1000))
            model.updateLanguage(AppLanguage.JA)
            runCurrent()
            model.state.value.choices
                .all { it.language == AppLanguage.JA } shouldBe true
            model.state.value.phase shouldBe GlancePhase.CHOOSING
            answer(model, correct = true)
        }
}

internal class GlanceContent : ContentRepository {
    var failReads = false
    var beforeRead: suspend (AppLanguage) -> Unit = {}
    var cards: List<Triple<String, String, Pair<String, String>>> =
        listOf(
            Triple("exit", "출구", "Way out" to "出口"),
            Triple("transfer", "환승", "Transfer" to "乗り換え"),
            Triple("takeout", "포장", "To go" to "持ち帰り"),
            Triple("restroom", "화장실", "Restroom" to "トイレ"),
            Triple("subway", "지하철", "Subway" to "地下鉄"),
        )

    override suspend fun version(): String = "v1"

    override suspend fun cards(language: AppLanguage): List<LocalizedCard> {
        beforeRead(language)
        check(!failReads) { "injected" }
        return cards.map { (id, korean, meanings) ->
            fun translation(meaning: String) = CardTranslation(meaning, "", "", "", "", null, null, PublicationStatus.DRAFT)
            val meaning = if (language == AppLanguage.JA) meanings.second else meanings.first
            LocalizedCard(
                ContentCard(
                    CardId(id),
                    1,
                    Category.DAILY,
                    korean,
                    "$id.webp",
                    "$id.ogg",
                    FocusRegion(0.0, 0.0, 1.0, 1.0),
                    mapOf("en" to translation(meanings.first)),
                ),
                LocalizedContent(translation(meaning), language, false),
            )
        }
    }
}
