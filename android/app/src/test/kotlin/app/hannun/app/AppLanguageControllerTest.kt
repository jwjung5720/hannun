package app.hannun.app

import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.AppSettings
import app.hannun.core.domain.port.NoopLogger
import app.hannun.core.domain.port.SettingsRepository
import app.hannun.core.testing.InMemorySettingsStore
import app.hannun.core.testing.TestAppDispatchers
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class AppLanguageControllerTest {
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test
    fun `an older resume mirror cannot overwrite a newer app language choice`(): Unit =
        runTest {
            val entered = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            val preferences =
                object : SettingsRepository {
                    override val values = MutableStateFlow(saved)
                    private var first = true

                    override suspend fun update(transform: (AppSettings) -> AppSettings) {
                        val next = transform(values.value)
                        if (first) {
                            first = false
                            entered.complete(Unit)
                            release.await()
                        }
                        values.value = next
                    }
                }
            val controller =
                AndroidAppLanguageController(preferences, TestAppDispatchers(StandardTestDispatcher(testScheduler)), NoopLogger, platform)
            selected = "ja"
            val resumed = launch { controller.synchronize() }
            entered.await()
            val changed = launch { controller.setLanguage(AppLanguage.EN) }
            runCurrent()
            release.complete(Unit)
            resumed.join()
            changed.join()
            selected shouldBe "en"
            preferences.values.value.appLanguage shouldBe "en"
        }

    private val saved = AppSettings(onboarded = true, selectedCategory = "FOOD", appLanguage = "en")
    private val settings = InMemorySettingsStore(saved)
    private var selected: String? = "en"
    private var applyFails = false
    private val applied = mutableListOf<String>()
    private val platform =
        object : AppLanguagePlatform {
            override fun currentTag() = selected

            override fun apply(tag: String) {
                check(!applyFails)
                selected = tag
                applied += tag
            }
        }

    @Test
    fun `L10N-14 an app choice changes the platform and mirrors only its language preference`(): Unit =
        runTest {
            val controller =
                AndroidAppLanguageController(settings, TestAppDispatchers(StandardTestDispatcher(testScheduler)), NoopLogger, platform)
            controller.setLanguage(AppLanguage.JA)
            applied shouldBe listOf("ja")
            settings.values.value shouldBe saved.copy(appLanguage = "ja")
        }

    @Test
    fun `L10N-15 system app language changes are mirrored without overriding the platform`(): Unit =
        runTest {
            val controller =
                AndroidAppLanguageController(settings, TestAppDispatchers(StandardTestDispatcher(testScheduler)), NoopLogger, platform)
            selected = "ja-JP"
            controller.synchronize()
            settings.values.value.appLanguage shouldBe "ja"
            selected = null
            controller.synchronize()
            settings.values.value.appLanguage shouldBe null
            applied.size shouldBe 0
        }

    @Test
    fun `a rejected platform choice leaves the previous preference intact`(): Unit =
        runTest {
            val controller =
                AndroidAppLanguageController(settings, TestAppDispatchers(StandardTestDispatcher(testScheduler)), NoopLogger, platform)
            applyFails = true
            var rejected = false
            try {
                controller.setLanguage(AppLanguage.JA)
            } catch (_: IllegalStateException) {
                rejected = true
            }
            rejected shouldBe true
            settings.values.value shouldBe saved
            applied.size shouldBe 0
        }

    @Test
    fun `a mirror write failure cannot undo a choice already saved by the platform`(): Unit =
        runTest {
            val controller =
                AndroidAppLanguageController(settings, TestAppDispatchers(StandardTestDispatcher(testScheduler)), NoopLogger, platform)
            settings.failWrites = true
            controller.setLanguage(AppLanguage.JA)
            selected shouldBe "ja"
            settings.failWrites = false
            controller.synchronize()
            settings.values.value.appLanguage shouldBe "ja"
        }
}
