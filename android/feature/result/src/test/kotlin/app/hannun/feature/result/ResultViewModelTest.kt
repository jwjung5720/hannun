package app.hannun.feature.result

import app.hannun.core.domain.CurrentTime
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.LocalizedCard
import app.hannun.core.domain.model.LocalizedContent
import app.hannun.core.domain.model.Rating
import app.hannun.core.domain.model.SessionMode
import app.hannun.core.domain.model.SessionStatus
import app.hannun.core.domain.port.ContentRepository
import app.hannun.core.domain.rules.SessionPlanner
import app.hannun.core.domain.usecase.FinalizeSession
import app.hannun.core.domain.usecase.GetSessionResult
import app.hannun.core.domain.usecase.RateCard
import app.hannun.core.domain.usecase.RateCommand
import app.hannun.core.domain.usecase.StartSession
import app.hannun.core.domain.usecase.UndoRating
import app.hannun.core.testing.FakeClock
import app.hannun.core.testing.FaultInjectingLearningStore
import app.hannun.core.testing.InMemoryLearningStore
import app.hannun.core.testing.SequentialIdGenerator
import app.hannun.core.testing.aSession
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class ResultViewModelTest {
    @Test
    fun `failed next practice preserves undo and retry creates only one new session`(): Unit =
        runTest {
            finish(Rating.AGAIN)
            val model = model(this)
            runCurrent()
            faulty.failOn = FaultInjectingLearningStore.Operation.SAVE_SESSION
            model.accept(ResultIntent.PracticeMissed)
            runCurrent()
            store
                .snapshot()
                .sessions
                .getValue(session.id)
                .status shouldBe SessionStatus.RESULT_PENDING
            store
                .snapshot()
                .sessions
                .getValue(session.id)
                .undoableEventId shouldBe
                app.hannun.core.domain.model
                    .EventId("rating")
            store.snapshot().sessions.size shouldBe 1
            faulty.failOn = null
            model.accept(ResultIntent.Retry)
            model.accept(ResultIntent.Retry)
            runCurrent()
            store.snapshot().sessions.size shouldBe 2
            store.transaction { it.openSession() }!!.mode shouldBe SessionMode.PRACTICE
        }

    @Test
    fun `failed undo keeps the result and retry reverses the saved rating`(): Unit =
        runTest {
            finish()
            val model = model(this)
            runCurrent()
            faulty.failOn = FaultInjectingLearningStore.Operation.SAVE_EVENT
            model.accept(ResultIntent.Undo)
            runCurrent()
            store.snapshot().events.count { it.isValid } shouldBe 1
            faulty.failOn = null
            model.accept(ResultIntent.Retry)
            runCurrent()
            store.snapshot().events.count { it.isValid } shouldBe 0
            model.state.value.navigating shouldBe true
        }

    @Test
    fun `retry after a failed exit repeats finalization instead of only refreshing the result`(): Unit =
        runTest {
            finish()
            val model = model(this)
            runCurrent()
            faulty.failOn = FaultInjectingLearningStore.Operation.SAVE_SESSION
            model.accept(ResultIntent.Home)
            runCurrent()
            faulty.failOn = null
            model.accept(ResultIntent.Retry)
            runCurrent()
            store
                .snapshot()
                .sessions
                .getValue(session.id)
                .status shouldBe SessionStatus.COMPLETED
            model.state.value.navigating shouldBe true
        }

    @Test
    fun `a result undone by another caller is removed when refreshed`(): Unit =
        runTest {
            finish()
            val model = model(this)
            runCurrent()
            UndoRating(store, time)(session.id)
            model.accept(ResultIntent.Retry)
            runCurrent()
            model.state.value.summary shouldBe null
            model.state.value.error shouldBe ResultUiError.UNAVAILABLE
        }

    @Test
    fun `expired undo is reported as unavailable rather than storage failure`(): Unit =
        runTest {
            finish()
            val model = model(this)
            runCurrent()
            FinalizeSession(store, time)(session.id)
            model.accept(ResultIntent.Undo)
            runCurrent()
            model.state.value.error shouldBe ResultUiError.UNAVAILABLE
            model.state.value.summary!!
                .view.session.undoableEventId shouldBe null
        }

    private val store = InMemoryLearningStore()
    private val faulty = FaultInjectingLearningStore(store)
    private val time = CurrentTime(FakeClock())
    private val ids = SequentialIdGenerator("next")
    private val session = aSession(cardIds = listOf("a"))
    private val text =
        app.hannun.core.domain.model.CardTranslation(
            "Sign",
            "context",
            "문장",
            "phrase",
            "sign",
            null,
            null,
            app.hannun.core.domain.model.PublicationStatus.PUBLISHED,
        )
    private val card =
        app.hannun.core.domain.model.ContentCard(
            CardId("a"),
            1,
            app.hannun.core.domain.model.Category.DAILY,
            "표지",
            "a.webp",
            "a.ogg",
            app.hannun.core.domain.model
                .FocusRegion(0.0, 0.0, 1.0, 1.0),
            mapOf("en" to text),
        )
    private val content =
        object : ContentRepository {
            override suspend fun version() = "base-1"

            override suspend fun cards(language: AppLanguage): List<LocalizedCard> =
                listOf(LocalizedCard(card, LocalizedContent(text, AppLanguage.EN, false)))
        }

    private fun model(scope: CoroutineScope) =
        ResultViewModel(
            session.id,
            content,
            AppLanguage.EN,
            GetSessionResult(faulty, SessionPlanner(), time),
            FinalizeSession(faulty, time),
            UndoRating(faulty, time),
            StartSession(faulty, SessionPlanner(), ids, time),
            scope,
        )

    private suspend fun finish(rating: Rating = Rating.GOT_IT) {
        store.transaction { it.saveSession(session) }
        RateCard(store, time)(
            RateCommand(
                session.id,
                CardId("a"),
                rating,
                app.hannun.core.domain.model
                    .EventId("rating"),
            ),
        )
    }

    @Test
    fun `home finalizes once and rapid duplicate exits emit one navigation`(): Unit =
        runTest {
            finish()
            val model = model(this)
            val effects = mutableListOf<ResultEffect>()
            backgroundScope.launch { model.effects.collect { effects += it } }
            runCurrent()
            model.state.value.summary!!
                .view.completedCount shouldBe 1
            model.state.value.summary!!
                .nextCount shouldBe 0
            model.accept(ResultIntent.Home)
            model.accept(ResultIntent.Home)
            runCurrent()
            effects shouldBe listOf(ResultEffect.Home)
            store
                .snapshot()
                .sessions
                .getValue(session.id)
                .status shouldBe SessionStatus.COMPLETED
            store
                .snapshot()
                .sessions
                .getValue(session.id)
                .undoableEventId shouldBe null
        }

    @Test
    fun `result undo returns to learning with the rating reversed`(): Unit =
        runTest {
            finish()
            val model = model(this)
            val effects = mutableListOf<ResultEffect>()
            backgroundScope.launch { model.effects.collect { effects += it } }
            runCurrent()
            model.accept(ResultIntent.Undo)
            runCurrent()
            effects shouldBe listOf(ResultEffect.Learn(session.id))
            store
                .snapshot()
                .sessions
                .getValue(session.id)
                .status shouldBe SessionStatus.ACTIVE
            store.snapshot().events.count { it.isValid } shouldBe 0
        }

    @Test
    fun `missed practice atomically completes the previous result and creates a practice session`(): Unit =
        runTest {
            finish(Rating.AGAIN)
            val model = model(this)
            runCurrent()
            model.accept(ResultIntent.PracticeMissed)
            runCurrent()
            val open = store.transaction { it.openSession() }!!
            open.mode shouldBe SessionMode.PRACTICE
            open.orderedCardIds shouldBe listOf(CardId("a"))
            store
                .snapshot()
                .sessions
                .getValue(session.id)
                .status shouldBe SessionStatus.COMPLETED
        }

    @Test
    fun `failed finalize keeps the result and undo right for explicit retry`(): Unit =
        runTest {
            finish()
            val model = model(this)
            runCurrent()
            faulty.failOn = FaultInjectingLearningStore.Operation.SAVE_SESSION
            model.accept(ResultIntent.Home)
            runCurrent()
            model.state.value.error shouldBe ResultUiError.STORAGE
            store
                .snapshot()
                .sessions
                .getValue(session.id)
                .status shouldBe SessionStatus.RESULT_PENDING
            faulty.failOn = null
            model.accept(ResultIntent.Home)
            runCurrent()
            store
                .snapshot()
                .sessions
                .getValue(session.id)
                .status shouldBe SessionStatus.COMPLETED
        }
}
