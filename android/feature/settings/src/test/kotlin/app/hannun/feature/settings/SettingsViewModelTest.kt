package app.hannun.feature.settings

import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.AppSettings
import app.hannun.core.domain.model.ContentUpdateState
import app.hannun.core.domain.model.LocalizedCard
import app.hannun.core.domain.port.AppLanguageController
import app.hannun.core.domain.port.ContentRepository
import app.hannun.core.domain.port.ContentUpdater
import app.hannun.core.domain.port.NoopAnalyticsQueue
import app.hannun.core.domain.port.ProgressResetter
import app.hannun.core.domain.usecase.ConsentAnalyticsTracker
import app.hannun.core.testing.InMemorySettingsStore
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    @Test
    fun `manual update status survives an unrelated preference change`(): Unit =
        runTest {
            var checks = 0
            val updates = MutableStateFlow<ContentUpdateState>(ContentUpdateState.Idle)
            val updater =
                object : ContentUpdater {
                    override val state = updates

                    override suspend fun check() {
                        checks++
                        updates.value = ContentUpdateState.Current
                    }
                }
            val model =
                SettingsViewModel(settings, content, analytics, resetter, AppLanguage.EN, backgroundScope, languageController, updater)
            runCurrent()
            model.accept(SettingsIntent.CheckUpdates)
            runCurrent()
            checks shouldBe 1
            model.state.value.update shouldBe ContentUpdateState.Current
            model.accept(SettingsIntent.JapaneseReading(false))
            runCurrent()
            model.state.value.update shouldBe ContentUpdateState.Current
            resets shouldBe 0
        }

    private val saved = AppSettings(onboarded = true, selectedCategory = "FOOD", appLanguage = "ja", analyticsConsent = true)
    private val settings = InMemorySettingsStore(saved)
    private val analytics = ConsentAnalyticsTracker(settings, NoopAnalyticsQueue)
    private var metadataBarrier: CompletableDeferred<Unit>? = null
    private var metadataFails = false
    private val content =
        object : ContentRepository {
            override suspend fun version(): String {
                metadataBarrier?.await()
                check(!metadataFails)
                return "base-1"
            }

            override suspend fun cards(language: AppLanguage): List<LocalizedCard> = emptyList()
        }
    private var resets = 0
    private var failReset = false
    private var resetBarrier: CompletableDeferred<Unit>? = null
    private val resetter =
        object : ProgressResetter {
            override suspend fun resetProgress() {
                resets++
                resetBarrier?.await()
                check(!failReset)
            }
        }

    private val choices = mutableListOf<AppLanguage>()
    private var failLanguage = false
    private val languageController =
        object : AppLanguageController {
            override suspend fun setLanguage(language: AppLanguage) {
                check(!failLanguage)
                choices += language
                settings.update { it.copy(appLanguage = language.tag) }
            }
        }

    private fun model(scope: CoroutineScope) =
        SettingsViewModel(settings, content, analytics, resetter, AppLanguage.EN, scope, languageController)

    @Test
    fun `L10N-14 language choice requires a picker and retries the original failed choice`(): Unit =
        runTest {
            val model = model(backgroundScope)
            runCurrent()
            model.accept(SettingsIntent.ChooseLanguage(AppLanguage.JA))
            runCurrent()
            choices shouldBe emptyList()
            model.accept(SettingsIntent.RequestLanguage)
            model.state.value.chooseLanguage shouldBe true
            failLanguage = true
            model.accept(SettingsIntent.ChooseLanguage(AppLanguage.JA))
            runCurrent()
            model.state.value.error shouldBe SettingsError.PREFERENCES
            failLanguage = false
            model.accept(SettingsIntent.Retry)
            runCurrent()
            choices shouldBe listOf(AppLanguage.JA)
            settings.values.value.selectedCategory shouldBe "FOOD"
            model.state.value.chooseLanguage shouldBe false
        }

    @Test
    fun `cancelling the language picker changes no preference`(): Unit =
        runTest {
            val model = model(backgroundScope)
            runCurrent()
            model.accept(SettingsIntent.RequestLanguage)
            model.accept(SettingsIntent.CancelLanguage)
            model.state.value.chooseLanguage shouldBe false
            settings.values.value shouldBe saved
        }

    @Test
    fun `the optional Japanese reading preference changes without resetting learning preferences`(): Unit =
        runTest {
            val model = model(backgroundScope)
            runCurrent()
            model.accept(SettingsIntent.JapaneseReading(false))
            runCurrent()
            settings.values.value shouldBe saved.copy(showJapaneseReading = false)
        }

    @Test
    fun `late optional metadata failure cannot replace the failed reset error and its retry meaning`(): Unit =
        runTest {
            metadataBarrier = CompletableDeferred()
            val model = model(backgroundScope)
            runCurrent()
            failReset = true
            model.accept(SettingsIntent.RequestReset)
            model.accept(SettingsIntent.ConfirmReset)
            runCurrent()
            model.state.value.error shouldBe SettingsError.RESET
            metadataFails = true
            metadataBarrier!!.complete(Unit)
            runCurrent()
            model.state.value.error shouldBe SettingsError.RESET
        }

    @Test
    fun `reset requires confirmation locks duplicate taps and preserves preferences`(): Unit =
        runTest {
            val model = model(backgroundScope)
            runCurrent()
            model.accept(SettingsIntent.ConfirmReset)
            resets shouldBe 0
            model.accept(SettingsIntent.RequestReset)
            model.state.value.confirmReset shouldBe true
            resetBarrier = CompletableDeferred()
            model.accept(SettingsIntent.ConfirmReset)
            model.accept(SettingsIntent.ConfirmReset)
            runCurrent()
            resets shouldBe 1
            model.state.value.busy shouldBe true
            resetBarrier!!.complete(Unit)
            runCurrent()
            model.state.value.notice shouldBe SettingsNotice.RESET_DONE
            model.state.value.confirmReset shouldBe false
            settings.values.value shouldBe saved
        }

    @Test
    fun `failed reset gives an explicit retry without claiming success`(): Unit =
        runTest {
            val model = model(backgroundScope)
            runCurrent()
            failReset = true
            model.accept(SettingsIntent.RequestReset)
            model.accept(SettingsIntent.ConfirmReset)
            runCurrent()
            model.state.value.error shouldBe SettingsError.RESET
            model.state.value.notice shouldBe null
            failReset = false
            model.accept(SettingsIntent.Retry)
            runCurrent()
            resets shouldBe 2
            model.state.value.notice shouldBe SettingsNotice.RESET_DONE
        }

    @Test
    fun `analytics choice is persisted through the consent gate`(): Unit =
        runTest {
            val model = model(backgroundScope)
            runCurrent()
            model.accept(SettingsIntent.Consent(false))
            runCurrent()
            model.state.value.settings!!
                .analyticsConsent shouldBe false
            settings.values.value.selectedCategory shouldBe "FOOD"
        }
}
