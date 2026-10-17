package app.hannun.app

import app.hannun.core.domain.CurrentTime
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.AppSettings
import app.hannun.core.domain.model.LocalizedCard
import app.hannun.core.domain.model.SessionId
import app.hannun.core.domain.model.SessionStatus
import app.hannun.core.domain.port.ContentRepository
import app.hannun.core.domain.usecase.RecoverSessions
import app.hannun.core.testing.FakeClock
import app.hannun.core.testing.InMemoryLearningStore
import app.hannun.core.testing.InMemorySettingsStore
import app.hannun.core.testing.aSession
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class StartupViewModelTest {
    private class Content : ContentRepository {
        var fail = false

        override suspend fun version(): String {
            check(!fail)
            return "base-1"
        }

        override suspend fun cards(language: AppLanguage): List<LocalizedCard> = emptyList()
    }

    @Test
    fun `first launch resumes saved onboarding step and recovers pending results`(): Unit =
        runTest {
            val store = InMemoryLearningStore()
            store.transaction { it.saveSession(aSession("s1", status = SessionStatus.RESULT_PENDING, undoableEventId = "e1")) }
            val model =
                StartupViewModel(
                    InMemorySettingsStore(AppSettings(onboardingStep = 1)),
                    RecoverSessions(store, CurrentTime(FakeClock())),
                    Content(),
                    this,
                )
            runCurrent()
            model.state.value shouldBe StartupState.Onboarding
            store.transaction { it.session(SessionId("s1"))?.status } shouldBe SessionStatus.COMPLETED
            store.transaction { it.session(SessionId("s1"))?.undoableEventId } shouldBe null
        }

    @Test
    fun `completed onboarding routes home and content failure supports retry`(): Unit =
        runTest {
            val content = Content().also { it.fail = true }
            val settings = InMemorySettingsStore(AppSettings(onboarded = true))
            val model = StartupViewModel(settings, RecoverSessions(InMemoryLearningStore(), CurrentTime(FakeClock())), content, this)
            runCurrent()
            model.state.value shouldBe StartupState.Failed(StartupFailure.CONTENT)
            settings.values.value.onboarded shouldBe true
            content.fail = false
            model.retry()
            runCurrent()
            model.state.value shouldBe StartupState.Home
        }
}
