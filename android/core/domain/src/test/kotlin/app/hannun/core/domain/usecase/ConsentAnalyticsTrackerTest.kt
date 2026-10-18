package app.hannun.core.domain.usecase

import app.hannun.core.domain.model.AnalyticsEvent
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.port.AnalyticsQueue
import app.hannun.core.testing.InMemorySettingsStore
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class ConsentAnalyticsTrackerTest {
    private val settings = InMemorySettingsStore()
    private val events = mutableListOf<AnalyticsEvent>()
    private val queue =
        object : AnalyticsQueue {
            override suspend fun enqueue(event: AnalyticsEvent) {
                events += event
            }

            override suspend fun clear() {
                events.clear()
            }
        }
    private val event = AnalyticsEvent("session_completed", AppLanguage.EN)

    @Test
    fun `default off creates no queue and explicit consent permits localized events`(): Unit =
        runTest {
            val tracker = ConsentAnalyticsTracker(settings, queue)
            tracker.track(event)
            events.size shouldBe 0
            tracker.setConsent(true)
            settings.values.value.analyticsConsent shouldBe true
            tracker.track(event)
            events shouldBe listOf(event)
        }

    @Test
    fun `withdrawal clears unsent events and blocks later concurrent tracking`(): Unit =
        runTest {
            val tracker = ConsentAnalyticsTracker(settings, queue)
            tracker.setConsent(true)
            repeat(20) { launch { tracker.track(event) } }
            tracker.setConsent(false)
            repeat(20) { launch { tracker.track(event) } }
            testScheduler.runCurrent()
            events.size shouldBe 0
            settings.values.value.analyticsConsent shouldBe false
        }

    @Test
    fun `failed consent persistence never enables tracking`(): Unit =
        runTest {
            val tracker = ConsentAnalyticsTracker(settings, queue)
            settings.failWrites = true
            try {
                tracker.setConsent(true)
            } catch (_: IllegalStateException) {
            }
            tracker.track(event)
            events.size shouldBe 0
        }

    @Test
    fun `failed withdrawal persistence still clears and blocks this running process`(): Unit =
        runTest {
            val tracker = ConsentAnalyticsTracker(settings, queue)
            tracker.setConsent(true)
            tracker.track(event)
            settings.failWrites = true
            try {
                tracker.setConsent(false)
            } catch (_: IllegalStateException) {
            }
            tracker.track(event)
            events.size shouldBe 0
        }
}
