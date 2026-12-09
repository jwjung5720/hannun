package app.hannun.feature.home

import app.hannun.core.domain.CurrentTime
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.CardTranslation
import app.hannun.core.domain.model.Category
import app.hannun.core.domain.model.CategoryFilter
import app.hannun.core.domain.model.ContentCard
import app.hannun.core.domain.model.FocusRegion
import app.hannun.core.domain.model.LocalizedCard
import app.hannun.core.domain.model.LocalizedContent
import app.hannun.core.domain.model.PublicationStatus
import app.hannun.core.domain.model.SessionId
import app.hannun.core.domain.model.SessionMode
import app.hannun.core.domain.model.SessionStatus
import app.hannun.core.domain.port.ContentRepository
import app.hannun.core.domain.rules.SessionPlanner
import app.hannun.core.domain.usecase.GetHomeSummary
import app.hannun.core.domain.usecase.ResumeSession
import app.hannun.core.domain.usecase.StartSession
import app.hannun.core.testing.FakeClock
import app.hannun.core.testing.InMemoryLearningStore
import app.hannun.core.testing.InMemorySettingsStore
import app.hannun.core.testing.SequentialIdGenerator
import app.hannun.core.testing.aProgress
import app.hannun.core.testing.aSession
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import java.time.Instant

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    private val store = InMemoryLearningStore()
    private val settings = InMemorySettingsStore()
    private val clock = FakeClock(Instant.parse("2026-10-17T00:00:00Z"))
    private val ids = SequentialIdGenerator("home")
    private var catalog = listOf(card("food", Category.FOOD), card("daily", Category.DAILY))
    private var contentFails = false
    private val content =
        object : ContentRepository {
            override suspend fun version() = "test-pack"

            override suspend fun cards(language: AppLanguage): List<LocalizedCard> {
                check(!contentFails)
                return catalog
            }
        }

    private fun model(scope: CoroutineScope) =
        HomeViewModel(
            settings,
            content,
            AppLanguage.EN,
            GetHomeSummary(store, SessionPlanner(), CurrentTime(clock)),
            StartSession(store, SessionPlanner(), ids, CurrentTime(clock)),
            ResumeSession(store),
            scope,
        )

    @Test
    fun `selection survives recreation and failed preference write does not change category`(): Unit =
        runTest {
            val model = model(this)
            runCurrent()
            model.accept(HomeIntent.SelectCategory(CategoryFilter.Only(Category.FOOD)))
            runCurrent()
            val recreated = model(this)
            runCurrent()
            recreated.state.value.category shouldBe CategoryFilter.Only(Category.FOOD)
            recreated.state.value.summary!!
                .practiceCount shouldBe 1
            settings.failWrites = true
            recreated.accept(HomeIntent.SelectCategory(CategoryFilter.Only(Category.DAILY)))
            runCurrent()
            recreated.state.value.category shouldBe CategoryFilter.Only(Category.FOOD)
            recreated.state.value.error shouldBe HomeError.STORAGE
        }

    @Test
    fun `active session requires confirmation and cancel leaves every stored value unchanged`(): Unit =
        runTest {
            store.transaction { it.saveSession(aSession(cardIds = listOf("daily"))) }
            val model = model(this)
            runCurrent()
            val before = store.snapshot()
            model.accept(HomeIntent.Start(SessionMode.TODAY))
            runCurrent()
            model.state.value.pendingMode shouldBe SessionMode.TODAY
            store.snapshot() shouldBe before
            model.accept(HomeIntent.DismissConfirmation)
            model.state.value.pendingMode shouldBe null
            store.snapshot() shouldBe before
        }

    @Test
    fun `confirmed replacement keeps ratings and duplicate taps create only one session`(): Unit =
        runTest {
            store.transaction {
                it.saveSession(aSession(cardIds = listOf("daily")))
                it.saveProgress(aProgress("daily"))
            }
            val model = model(this)
            runCurrent()
            model.accept(HomeIntent.Start(SessionMode.TODAY))
            runCurrent()
            model.accept(HomeIntent.ConfirmNew)
            model.accept(HomeIntent.ConfirmNew)
            runCurrent()
            store.snapshot().sessions.size shouldBe 2
            store.snapshot().sessions[SessionId("session")]!!.status shouldBe SessionStatus.ABANDONED
            store.snapshot().progress.size shouldBe 1
            model.effects.first().sessionId shouldBe store.transaction { it.openSession() }!!.id
        }

    @Test
    fun `resume preserves original session and clears previous undo right`(): Unit =
        runTest {
            store.transaction { it.saveSession(aSession(cardIds = listOf("daily"), undoableEventId = "last")) }
            val model = model(this)
            runCurrent()
            model.accept(HomeIntent.Start(SessionMode.PRACTICE))
            runCurrent()
            model.accept(HomeIntent.Resume)
            runCurrent()
            model.effects.first().sessionId shouldBe SessionId("session")
            store.transaction { it.openSession() }!!.undoableEventId shouldBe null
            store.snapshot().sessions.size shouldBe 1
        }

    @Test
    fun `published empty catalog reports no signs and creates no session`(): Unit =
        runTest {
            catalog = emptyList()
            val model = model(this)
            runCurrent()
            model.state.value.summary!!
                .total shouldBe 0
            model.accept(HomeIntent.Start(SessionMode.PRACTICE))
            runCurrent()
            model.state.value.error shouldBe HomeError.EMPTY
            store.snapshot().sessions.size shouldBe 0
        }

    @Test
    fun `refresh recalculates dates and retries content failure without writing learning data`(): Unit =
        runTest {
            contentFails = true
            val model = model(this)
            runCurrent()
            model.state.value.error shouldBe HomeError.CONTENT
            contentFails = false
            model.accept(HomeIntent.Refresh)
            runCurrent()
            model.state.value.summary!!
                .todayCount shouldBe 2
            store.transaction { it.saveProgress(aProgress("daily", dueDate = CurrentTime(clock).today().plusDays(1))) }
            model.accept(HomeIntent.Refresh)
            runCurrent()
            model.state.value.summary!!
                .todayCount shouldBe 1
            clock.advance(java.time.Duration.ofDays(1))
            model.accept(HomeIntent.Refresh)
            runCurrent()
            model.state.value.summary!!
                .reviewDue shouldBe 1
        }

    @Test
    fun `failed refresh after an external session starts never opens an unusable confirmation`(): Unit =
        runTest {
            val model = model(this)
            runCurrent()
            store.transaction { it.saveSession(aSession(cardIds = listOf("daily"))) }
            contentFails = true
            model.accept(HomeIntent.Start(SessionMode.TODAY))
            runCurrent()
            model.state.value.error shouldBe HomeError.CONTENT
            model.state.value.pendingMode shouldBe null
            store.snapshot().sessions.size shouldBe 1
        }

    @Test
    fun `resuming a session abandoned externally refreshes the obsolete resume card`(): Unit =
        runTest {
            val session = aSession(cardIds = listOf("daily"))
            store.transaction { it.saveSession(session) }
            val model = model(this)
            runCurrent()
            store.transaction { it.saveSession(session.copy(status = SessionStatus.ABANDONED)) }
            model.accept(HomeIntent.Resume)
            runCurrent()
            model.state.value.summary!!
                .resume shouldBe null
            model.state.value.error shouldBe HomeError.UNAVAILABLE
            store.snapshot().sessions.size shouldBe 1
        }

    private fun card(
        id: String,
        category: Category,
    ): LocalizedCard {
        val translation =
            CardTranslation("test meaning", "test context", "테스트", "test phrase", "test sign", null, null, PublicationStatus.PUBLISHED)
        return LocalizedCard(
            ContentCard(
                CardId(id),
                1,
                category,
                "테스트",
                "image.webp",
                "audio.ogg",
                FocusRegion(0.0, 0.0, 1.0, 1.0),
                mapOf(
                    "en" to translation,
                ),
            ),
            LocalizedContent(translation, AppLanguage.EN, false),
        )
    }
}
