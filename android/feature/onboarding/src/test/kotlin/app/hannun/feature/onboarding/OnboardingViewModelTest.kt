package app.hannun.feature.onboarding

import app.hannun.core.domain.model.AppSettings
import app.hannun.core.domain.port.SettingsRepository
import app.hannun.core.testing.InMemorySettingsStore
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class OnboardingViewModelTest {
    @Test
    fun `UI-29 saved step resumes after constructing a new view model`(): Unit =
        runTest {
            val settings = InMemorySettingsStore()
            val model = OnboardingViewModel(settings, this)
            runCurrent()
            model.next()
            runCurrent()
            settings.values.value.onboardingStep shouldBe 1
            val recreated = OnboardingViewModel(settings, this)
            runCurrent()
            recreated.state.value.step shouldBe 1
            recreated.state.value.finished shouldBe false
        }

    @Test
    fun `back persists previous step and never moves below zero`(): Unit =
        runTest {
            val settings = InMemorySettingsStore(AppSettings(onboardingStep = 2))
            val model = OnboardingViewModel(settings, this)
            runCurrent()
            repeat(3) {
                model.back()
                runCurrent()
            }
            model.state.value.step shouldBe 0
            settings.values.value.onboardingStep shouldBe 0
        }

    @Test
    fun `last continue and skip persist completion without analytics consent`(): Unit =
        runTest {
            val settings = InMemorySettingsStore(AppSettings(onboardingStep = 2))
            val model = OnboardingViewModel(settings, this)
            runCurrent()
            model.next()
            runCurrent()
            settings.values.value.onboarded shouldBe true
            settings.values.value.analyticsConsent shouldBe false
            model.state.value.finished shouldBe true
            val skippedSettings = InMemorySettingsStore()
            val skipped = OnboardingViewModel(skippedSettings, this)
            runCurrent()
            skipped.skip()
            runCurrent()
            skippedSettings.values.value.onboarded shouldBe true
        }

    @Test
    fun `failed save keeps current step and allows explicit retry`(): Unit =
        runTest {
            val settings = InMemorySettingsStore()
            val model = OnboardingViewModel(settings, this)
            runCurrent()
            settings.failWrites = true
            model.next()
            runCurrent()
            model.state.value.step shouldBe 0
            model.state.value.saveFailed shouldBe true
            settings.failWrites = false
            model.next()
            runCurrent()
            model.state.value.step shouldBe 1
            model.state.value.saveFailed shouldBe false
        }

    @Test
    fun `rapid duplicate actions cannot skip an unsaved step`(): Unit =
        runTest {
            val settings = InMemorySettingsStore()
            val model = OnboardingViewModel(settings, this)
            runCurrent()
            repeat(5) { model.next() }
            runCurrent()
            model.state.value.step shouldBe 1
        }

    @Test
    fun `view introduction starts at first step and preserves completed onboarding`(): Unit =
        runTest {
            val settings = InMemorySettingsStore(AppSettings(onboardingStep = 2, onboarded = true))
            val model = OnboardingViewModel(settings, this, replay = true)
            runCurrent()
            model.state.value.step shouldBe 0
            model.state.value.finished shouldBe false
            model.next()
            runCurrent()
            settings.values.value.onboarded shouldBe true
        }

    @Test
    fun `failed initial read cannot overwrite a saved step and can retry`(): Unit =
        runTest {
            val stored = InMemorySettingsStore(AppSettings(onboardingStep = 2))
            var failRead = true
            val settings =
                object : SettingsRepository {
                    override val values: Flow<AppSettings> =
                        flow {
                            check(!failRead) { "injected read failure" }
                            emitAll(stored.values)
                        }

                    override suspend fun update(transform: (AppSettings) -> AppSettings) = stored.update(transform)
                }
            val model = OnboardingViewModel(settings, this)
            runCurrent()
            model.next()
            runCurrent()
            stored.values.value.onboardingStep shouldBe 2
            failRead = false
            model.load()
            runCurrent()
            model.state.value.step shouldBe 2
        }
}
