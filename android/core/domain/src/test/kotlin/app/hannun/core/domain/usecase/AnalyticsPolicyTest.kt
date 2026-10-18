package app.hannun.core.domain.usecase

import app.hannun.core.domain.model.AnalyticsEvent
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.rules.AnalyticsPolicy
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class AnalyticsPolicyTest {
    private val event =
        AnalyticsEvent(
            "card_rated",
            AppLanguage.JA,
            mapOf(
                "event_id" to "e1",
                "session_id" to "s1",
                "card_id" to "restroom",
                "direction" to "GOT_IT",
                "input" to "button",
            ),
        )

    @Test
    fun `only complete known event schemas with bounded identifiers are accepted`() {
        AnalyticsPolicy.accepts(event) shouldBe true
        AnalyticsPolicy.accepts(event.copy(name = "unknown")) shouldBe false
        AnalyticsPolicy.accepts(event.copy(properties = event.properties - "event_id")) shouldBe false
        AnalyticsPolicy.accepts(event.copy(properties = event.properties + ("email" to "private@example.com"))) shouldBe false
        AnalyticsPolicy.accepts(event.copy(properties = event.properties + ("card_id" to "private@example.com"))) shouldBe false
        AnalyticsPolicy.accepts(event.copy(properties = event.properties + ("input" to "other"))) shouldBe false
    }
}
