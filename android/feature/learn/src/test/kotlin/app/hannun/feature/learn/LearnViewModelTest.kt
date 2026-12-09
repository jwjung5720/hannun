package app.hannun.feature.learn

import androidx.lifecycle.ViewModelStore
import app.hannun.core.domain.CurrentTime
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.CardTranslation
import app.hannun.core.domain.model.Category
import app.hannun.core.domain.model.ContentCard
import app.hannun.core.domain.model.ContentCatalog
import app.hannun.core.domain.model.EventId
import app.hannun.core.domain.model.FocusRegion
import app.hannun.core.domain.model.LocalizedCard
import app.hannun.core.domain.model.LocalizedContent
import app.hannun.core.domain.model.PublicationStatus
import app.hannun.core.domain.model.Rating
import app.hannun.core.domain.port.ContentRepository
import app.hannun.core.domain.usecase.LoadSession
import app.hannun.core.domain.usecase.RateCard
import app.hannun.core.domain.usecase.RateCommand
import app.hannun.core.domain.usecase.SkipCard
import app.hannun.core.domain.usecase.UndoRating
import app.hannun.core.testing.FakeClock
import app.hannun.core.testing.FaultInjectingLearningStore
import app.hannun.core.testing.InMemoryLearningStore
import app.hannun.core.testing.SequentialIdGenerator
import app.hannun.core.testing.aSession
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class LearnViewModelTest {
    private val telemetry = mutableListOf<app.hannun.core.domain.model.AnalyticsEvent>()

    @Test
    fun `content failure telemetry contains a bounded code and no exception or card text`(): Unit =
        runTest {
            store.transaction { it.saveSession(session) }
            contentFails = true
            model(this)
            runCurrent()
            telemetry.single { it.name == "content_error" }.properties shouldBe
                mapOf("pack_version" to "unknown", "error_code" to "CONTENT")
        }

    private val tracker =
        object : app.hannun.core.domain.port.AnalyticsTracker {
            override suspend fun track(event: app.hannun.core.domain.model.AnalyticsEvent) {
                telemetry += event
            }

            override suspend fun setConsent(enabled: Boolean) = Unit
        }

    @Test
    fun `card telemetry is emitted only after a successful save and preserves retry input and current locale`(): Unit =
        runTest {
            store.transaction { it.saveSession(session) }
            val model = model(this)
            runCurrent()
            model.updateLanguage(AppLanguage.JA)
            runCurrent()
            faulty.failOn = FaultInjectingLearningStore.Operation.SAVE_PROGRESS
            model.accept(LearnIntent.Commit(Rating.AGAIN, CommitSource.KEY))
            runCurrent()
            telemetry.filter { it.name == "card_rated" } shouldBe emptyList()
            model.accept(LearnIntent.ReturnFinished(model.state.value.token))
            faulty.failOn = null
            model.accept(LearnIntent.RetryFailed)
            runCurrent()
            val rated = telemetry.single { it.name == "card_rated" }
            rated.uiLocale shouldBe AppLanguage.JA
            rated.properties["input"] shouldBe "key"
            rated.properties["direction"] shouldBe "AGAIN"
        }

    @Test
    fun `A11Y-03 answer controls respect the accessibility recommended timeout`(): Unit =
        runTest {
            stripTimeout = 12_000
            store.transaction { it.saveSession(session) }
            val model = model(this)
            runCurrent()
            model.accept(LearnIntent.Commit(Rating.GOT_IT, CommitSource.BUTTON))
            model.accept(LearnIntent.FlightFinished(model.state.value.token))
            runCurrent()
            advanceTimeBy(4_001)
            runCurrent()
            (model.state.value.strip != null) shouldBe true
            advanceTimeBy(7_999)
            runCurrent()
            model.state.value.strip shouldBe null
        }

    @Test
    fun `withdrawing a failed undo target also clears its obsolete retry and storage error`(): Unit =
        runTest {
            store.transaction { it.saveSession(session) }
            val model = model(this)
            runCurrent()
            model.accept(LearnIntent.Commit(Rating.GOT_IT, CommitSource.BUTTON))
            model.accept(LearnIntent.FlightFinished(model.state.value.token))
            runCurrent()
            faulty.failOn = FaultInjectingLearningStore.Operation.DELETE_PROGRESS
            model.accept(LearnIntent.UndoClicked)
            runCurrent()
            model.state.value.retry shouldBe LearnRetry.Undo
            faulty.failOn = null
            activeVersion = "pack-2"
            withdrawn = setOf(CardId("a"))
            model.refreshContent()
            runCurrent()
            model.state.value.undoAvailable shouldBe false
            model.state.value.retry shouldBe null
            model.state.value.error shouldBe null
            store
                .snapshot()
                .events
                .single()
                .isValid shouldBe true
        }

    @Test
    fun `E2E-06 skipping a failed photo decreases the denominator without creating a rating`(): Unit =
        runTest {
            store.transaction { it.saveSession(session) }
            val model = model(this)
            runCurrent()
            model.accept(LearnIntent.ImageFailed(CardId("a")))
            model.accept(LearnIntent.SkipCard)
            runCurrent()
            model.state.value.front!!
                .id shouldBe CardId("b")
            model.state.value.view!!
                .plannedCount shouldBe 2
            model.state.value.view!!
                .completedCount shouldBe 0
            model.state.value.view!!
                .skippedCount shouldBe 1
            store.snapshot().events.size shouldBe 0
            model.state.value.strip shouldBe null
        }

    private val store = InMemoryLearningStore()
    private val faulty = FaultInjectingLearningStore(store)
    private val time = CurrentTime(FakeClock())
    private val session = aSession(cardIds = listOf("a", "b", "c"))
    private var contentFails = false
    private var stripTimeout = ANSWER_STRIP_DURATION_MS
    private var activeVersion = "pack-1"
    private var withdrawn = emptySet<CardId>()
    private val content =
        object : ContentRepository {
            override suspend fun version() = activeVersion

            override suspend fun cards(language: AppLanguage): List<LocalizedCard> = catalog(language).cards

            override suspend fun catalog(
                language: AppLanguage,
                version: String?,
            ): ContentCatalog {
                check(!contentFails)
                val selected = version ?: activeVersion
                val old = selected == "pack-1"
                val cards =
                    session.orderedCardIds.filter { old || it !in withdrawn }.map { id ->
                        val text =
                            CardTranslation(
                                "${language.tag} ${if (old) "meaning" else "updated"} ${id.value}",
                                "context",
                                "문장",
                                "phrase",
                                "sign",
                                null,
                                null,
                                PublicationStatus.PUBLISHED,
                            )
                        LocalizedCard(
                            ContentCard(
                                id,
                                if (old) 1 else 2,
                                Category.DAILY,
                                "표지${id.value}",
                                "${if (old) "" else "new-"}${id.value}.webp",
                                "${if (old) "" else "new-"}${id.value}.ogg",
                                FocusRegion(0.0, 0.0, 1.0, 1.0),
                                mapOf("en" to text),
                            ),
                            LocalizedContent(text, language, false),
                        )
                    }
                return ContentCatalog(selected, cards)
            }
        }

    private fun model(scope: CoroutineScope) =
        LearnViewModel(
            session.id,
            content,
            AppLanguage.EN,
            LoadSession(faulty),
            RateCard(faulty, time),
            UndoRating(faulty, time),
            SkipCard(faulty),
            SequentialIdGenerator("rating"),
            scope,
            answerStripDurationMillis = { stripTimeout },
            analytics = tracker,
        )

    @Test
    fun `loading an earlier session skips cards withdrawn by the current pack`(): Unit =
        runTest {
            store.transaction { it.saveSession(session) }
            activeVersion = "pack-2"
            withdrawn = setOf(CardId("a"))
            val model = model(this)
            runCurrent()
            model.state.value.front!!
                .id shouldBe CardId("b")
            model.state.value.front!!
                .meaning shouldBe "en meaning b"
            store.snapshot().events shouldBe emptyList()
        }

    @Test
    fun `CNT-20 refresh keeps the ongoing session catalog meaning and media pinned to its original version`(): Unit =
        runTest {
            store.transaction { it.saveSession(session) }
            val model = model(this)
            runCurrent()
            activeVersion = "pack-2"
            model.refreshContent()
            runCurrent()
            model.state.value.front!!
                .meaning shouldBe "en meaning a"
            model.state.value.front!!
                .image shouldBe "a.webp"
            model.state.value.view!!
                .session.packVersion shouldBe "pack-1"
        }

    @Test
    fun `CNT-19 an idle refresh skips a withdrawn front without adding an evaluation`(): Unit =
        runTest {
            store.transaction { it.saveSession(session) }
            val model = model(this)
            runCurrent()
            activeVersion = "pack-2"
            withdrawn = setOf(CardId("a"))
            model.refreshContent()
            runCurrent()
            model.state.value.front!!
                .id shouldBe CardId("b")
            model.state.value.front!!
                .meaning shouldBe "en meaning b"
            model.state.value.view!!
                .plannedCount shouldBe 2
            model.state.value.view!!
                .session.skippedCardIds shouldBe setOf(CardId("a"))
            store.snapshot().events shouldBe emptyList()
            store.snapshot().progress shouldBe emptyMap()
        }

    @Test
    fun `an update waits for the pending rating barrier before reconciling the next withdrawn card`(): Unit =
        runTest {
            store.transaction { it.saveSession(session) }
            val model = model(this)
            runCurrent()
            model.accept(LearnIntent.Commit(Rating.GOT_IT, CommitSource.BUTTON))
            runCurrent()
            val committing = model.state.value.phase
            activeVersion = "pack-2"
            withdrawn = setOf(CardId("b"))
            model.refreshContent()
            runCurrent()
            model.state.value.phase shouldBe committing
            model.state.value.front!!
                .id shouldBe CardId("a")
            model.accept(LearnIntent.FlightFinished(model.state.value.token))
            runCurrent()
            model.state.value.front!!
                .id shouldBe CardId("c")
            model.state.value.view!!
                .completedCount shouldBe 1
            model.state.value.view!!
                .plannedCount shouldBe 2
            model.state.value.strip!!
                .card.meaning shouldBe "en meaning a"
            model.state.value.undoAvailable shouldBe true
            store.snapshot().events.size shouldBe 1
        }

    @Test
    fun `a withdrawn last answer loses undo without erasing its stored evaluation`(): Unit =
        runTest {
            store.transaction { it.saveSession(session) }
            val model = model(this)
            runCurrent()
            model.accept(LearnIntent.Commit(Rating.GOT_IT, CommitSource.BUTTON))
            model.accept(LearnIntent.FlightFinished(model.state.value.token))
            runCurrent()
            activeVersion = "pack-2"
            withdrawn = setOf(CardId("a"))
            model.refreshContent()
            runCurrent()
            model.state.value.undoAvailable shouldBe false
            model.state.value.strip shouldBe null
            store
                .snapshot()
                .events
                .single()
                .isValid shouldBe true
            store.snapshot().progress.containsKey(CardId("a")) shouldBe true
        }

    @Test
    fun `a retry belonging to a withdrawn front cannot rate the replacement card`(): Unit =
        runTest {
            store.transaction { it.saveSession(session) }
            val model = model(this)
            runCurrent()
            faulty.failOn = FaultInjectingLearningStore.Operation.SAVE_PROGRESS
            model.accept(LearnIntent.Commit(Rating.GOT_IT, CommitSource.BUTTON))
            runCurrent()
            model.accept(LearnIntent.ReturnFinished(model.state.value.token))
            activeVersion = "pack-2"
            withdrawn = setOf(CardId("a"))
            model.refreshContent()
            runCurrent()
            model.state.value.front!!
                .id shouldBe CardId("b")
            model.state.value.retry shouldBe null
            faulty.failOn = null
            model.accept(LearnIntent.RetryFailed)
            runCurrent()
            store.snapshot().events shouldBe emptyList()
        }

    @Test
    fun `a late animation callback cannot expose the old language after translation loading failed`(): Unit =
        runTest {
            store.transaction { it.saveSession(session) }
            val model = model(this)
            runCurrent()
            model.accept(LearnIntent.Commit(Rating.GOT_IT, CommitSource.BUTTON))
            runCurrent()
            contentFails = true
            model.updateLanguage(AppLanguage.JA)
            runCurrent()
            model.state.value.error shouldBe LearnError.CONTENT
            model.accept(LearnIntent.FlightFinished(model.state.value.token))
            model.state.value.error shouldBe LearnError.CONTENT
            store.snapshot().events.size shouldBe 1
            contentFails = false
            model.load()
            runCurrent()
            model.state.value.front!!
                .meaning shouldBe "ja meaning b"
            model.state.value.strip!!
                .card.meaning shouldBe "ja meaning a"
            model.state.value.undoAvailable shouldBe true
        }

    @Test
    fun `an optional translation failure preserves the failed rating and its retry`(): Unit =
        runTest {
            store.transaction { it.saveSession(session) }
            val model = model(this)
            runCurrent()
            faulty.failOn = FaultInjectingLearningStore.Operation.SAVE_PROGRESS
            model.accept(LearnIntent.Commit(Rating.GOT_IT, CommitSource.BUTTON))
            runCurrent()
            model.state.value.error shouldBe LearnError.STORAGE
            contentFails = true
            model.updateLanguage(AppLanguage.JA)
            runCurrent()
            model.state.value.error shouldBe LearnError.STORAGE
            contentFails = false
            model.load()
            runCurrent()
            model.state.value.error shouldBe LearnError.STORAGE
            model.accept(LearnIntent.ReturnFinished(model.state.value.token))
            faulty.failOn = null
            model.accept(LearnIntent.RetryFailed)
            runCurrent()
            model.accept(LearnIntent.FlightFinished(model.state.value.token))
            store.snapshot().events.size shouldBe 1
            model.state.value.front!!
                .meaning shouldBe "ja meaning b"
        }

    @Test
    fun `E2E-09 language replacement preserves a saved rating waiting for its animation and subsequent undo`(): Unit =
        runTest {
            store.transaction { it.saveSession(session) }
            val model = model(this)
            runCurrent()
            model.accept(LearnIntent.Commit(Rating.GOT_IT, CommitSource.BUTTON))
            runCurrent()
            val committed = model.state.value
            model.updateLanguage(AppLanguage.JA)
            runCurrent()
            model.state.value.phase shouldBe committed.phase
            model.state.value.token shouldBe committed.token
            model.state.value.front!!
                .meaning shouldBe "ja meaning a"
            model.state.value.stack
                .map { it.meaning } shouldBe listOf("ja meaning b", "ja meaning c")
            model.accept(LearnIntent.FlightFinished(committed.token))
            model.state.value.strip!!
                .card.meaning shouldBe "ja meaning a"
            model.updateLanguage(AppLanguage.EN)
            runCurrent()
            model.state.value.strip!!
                .card.meaning shouldBe "en meaning a"
            model.state.value.undoAvailable shouldBe true
            model.accept(LearnIntent.UndoClicked)
            runCurrent()
            model.state.value.front!!
                .id shouldBe CardId("a")
            store.snapshot().events.count { it.undoneAt == null } shouldBe 0
        }

    @Test
    fun `a language choice during initial load uses the final requested catalog`(): Unit =
        runTest {
            store.transaction { it.saveSession(session) }
            val model = model(this)
            model.updateLanguage(AppLanguage.JA)
            runCurrent()
            model.state.value.front!!
                .meaning shouldBe "ja meaning a"
        }

    @Test
    fun `a stale front reloads the committed session instead of repeatedly retrying the wrong card`(): Unit =
        runTest {
            store.transaction { it.saveSession(session) }
            val model = model(this)
            runCurrent()
            RateCard(store, time)(RateCommand(session.id, CardId("a"), Rating.GOT_IT, EventId("external")))
            model.accept(LearnIntent.Commit(Rating.AGAIN, CommitSource.BUTTON))
            runCurrent()
            model.state.value.front!!
                .id shouldBe CardId("b")
            model.state.value.error shouldBe null
            model.state.value.view!!
                .completedCount shouldBe 1
            model.accept(LearnIntent.Commit(Rating.AGAIN, CommitSource.BUTTON))
            model.accept(LearnIntent.FlightFinished(1))
            runCurrent()
            model.state.value.front!!
                .id shouldBe CardId("b")
            model.accept(LearnIntent.FlightFinished(2))
            model.state.value.front!!
                .id shouldBe CardId("c")
            store.snapshot().events.size shouldBe 2
        }

    @Test
    fun `leaving after an initial load failure navigates home exactly once`(): Unit =
        runTest {
            val effects = mutableListOf<LearnEffect>()
            val model = model(this)
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.effects.collect { effects += it } }
            runCurrent()
            model.state.value.error shouldBe LearnError.UNAVAILABLE
            repeat(2) { model.accept(LearnIntent.LeaveClicked) }
            runCurrent()
            effects shouldBe listOf(LearnEffect.NavigateHome)
        }

    @Test
    fun `UI-09 duplicate input saves once and UI-11 strip expires at exactly four seconds`(): Unit =
        runTest {
            store.transaction { it.saveSession(session) }
            val model = model(this)
            runCurrent()
            model.state.value.front!!
                .id shouldBe CardId("a")
            model.state.value.stack
                .map { it.id } shouldBe listOf(CardId("b"), CardId("c"))
            repeat(3) { model.accept(LearnIntent.Commit(Rating.GOT_IT, CommitSource.BUTTON)) }
            runCurrent()
            store.snapshot().events.size shouldBe 1
            model.state.value.front!!
                .id shouldBe CardId("a")
            model.accept(LearnIntent.FlightFinished(1))
            runCurrent()
            model.state.value.front!!
                .id shouldBe CardId("b")
            advanceTimeBy(3999)
            runCurrent()
            model.state.value.strip!!
                .card.id shouldBe CardId("a")
            advanceTimeBy(1)
            runCurrent()
            model.state.value.strip shouldBe null
        }

    @Test
    fun `UI-17 replacement strip survives the previous deadline including background time`(): Unit =
        runTest {
            store.transaction { it.saveSession(session) }
            val model = model(this)
            runCurrent()
            model.accept(LearnIntent.Commit(Rating.AGAIN, CommitSource.SWIPE))
            model.accept(LearnIntent.FlightFinished(1))
            runCurrent()
            advanceTimeBy(3000)
            model.accept(LearnIntent.Commit(Rating.GOT_IT, CommitSource.KEY))
            model.accept(LearnIntent.FlightFinished(2))
            runCurrent()
            model.accept(LearnIntent.Backgrounded)
            advanceTimeBy(1000)
            runCurrent()
            model.state.value.strip!!
                .card.id shouldBe CardId("b")
            advanceTimeBy(3000)
            runCurrent()
            model.state.value.strip shouldBe null
            store.snapshot().events.size shouldBe 2
        }

    @Test
    fun `UI-14 rollback returns the card and retry uses a fresh id without duplicate progress`(): Unit =
        runTest {
            store.transaction { it.saveSession(session) }
            val model = model(this)
            runCurrent()
            faulty.failOn = FaultInjectingLearningStore.Operation.SAVE_PROGRESS
            model.accept(LearnIntent.Commit(Rating.GOT_IT, CommitSource.BUTTON))
            model.accept(LearnIntent.FlightFinished(1))
            runCurrent()
            model.state.value.phase shouldBe LearnPhase.Returning(1)
            store.snapshot().events.size shouldBe 0
            store.snapshot().progress.size shouldBe 0
            model.state.value.strip shouldBe null
            model.accept(LearnIntent.ReturnFinished(1))
            runCurrent()
            faulty.failOn = null
            model.accept(LearnIntent.Commit(Rating.AGAIN, CommitSource.BUTTON))
            model.accept(LearnIntent.FlightFinished(2))
            runCurrent()
            model.state.value.front!!
                .id shouldBe CardId("b")
            store
                .snapshot()
                .events
                .single()
                .id.value shouldBe "rating-2"
            store.snapshot().progress.size shouldBe 1
        }

    @Test
    fun `UI-19 undo restores front progress and cancels the strip job`(): Unit =
        runTest {
            store.transaction { it.saveSession(session) }
            val model = model(this)
            runCurrent()
            model.accept(LearnIntent.Commit(Rating.GOT_IT, CommitSource.BUTTON))
            model.accept(LearnIntent.FlightFinished(1))
            runCurrent()
            model.accept(LearnIntent.UndoClicked)
            runCurrent()
            model.state.value.front!!
                .id shouldBe CardId("a")
            model.state.value.strip shouldBe null
            model.state.value.undoAvailable shouldBe false
            store.snapshot().progress.size shouldBe 0
            store
                .snapshot()
                .events
                .single()
                .isValid shouldBe false
            advanceTimeBy(4000)
            runCurrent()
            model.state.value.front!!
                .id shouldBe CardId("a")
        }

    @Test
    fun `skipping every unavailable image navigates home without any rating`(): Unit =
        runTest {
            store.transaction { it.saveSession(session.copy(orderedCardIds = listOf(CardId("a")))) }
            val model = model(this)
            val effects = mutableListOf<LearnEffect>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.effects.collect { effects += it } }
            runCurrent()
            model.accept(LearnIntent.ImageFailed(CardId("a")))
            model.accept(LearnIntent.SkipCard)
            runCurrent()
            effects.shouldContain(LearnEffect.NavigateHome)
            effects.shouldContain(LearnEffect.NoCards)
            store.snapshot().events.size shouldBe 0
            store.snapshot().progress.size shouldBe 0
            model.state.value.view!!
                .plannedCount shouldBe 0
        }

    @Test
    fun `UI-18 clearing the route view model cancels its timer and owned scope`(): Unit =
        runTest {
            store.transaction { it.saveSession(session) }
            val owned = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))
            val model = model(owned)
            val viewModels = ViewModelStore().apply { put("learn", model) }
            runCurrent()
            model.accept(LearnIntent.Commit(Rating.GOT_IT, CommitSource.BUTTON))
            model.accept(LearnIntent.FlightFinished(1))
            runCurrent()
            val before = model.state.value
            viewModels.clear()
            owned.isActive shouldBe false
            advanceTimeBy(5000)
            runCurrent()
            model.state.value shouldBe before
        }

    @Test
    fun `system reduced motion arriving during initial load survives initialization`(): Unit =
        runTest {
            store.transaction { it.saveSession(session) }
            val model = model(this)
            val effects = mutableListOf<LearnEffect>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.effects.collect { effects += it } }
            model.accept(LearnIntent.MotionChanged(MotionMode.REDUCED))
            runCurrent()
            model.state.value.motion shouldBe MotionMode.REDUCED
            model.accept(LearnIntent.Commit(Rating.GOT_IT, CommitSource.BUTTON))
            runCurrent()
            effects.shouldContain(LearnEffect.Fly(1, Rating.GOT_IT, MotionMode.REDUCED))
        }

    @Test
    fun `content load failure can retry without mutating the existing session`(): Unit =
        runTest {
            store.transaction { it.saveSession(session) }
            contentFails = true
            val before = store.snapshot()
            val model = model(this)
            runCurrent()
            model.state.value.error shouldBe LearnError.CONTENT
            model.state.value.front shouldBe null
            contentFails = false
            model.load()
            runCurrent()
            model.state.value.front!!
                .id shouldBe CardId("a")
            model.state.value.error shouldBe null
            store.snapshot() shouldBe before
        }
}
