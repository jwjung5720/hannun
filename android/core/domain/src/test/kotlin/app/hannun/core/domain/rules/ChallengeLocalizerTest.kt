package app.hannun.core.domain.rules

import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.PublicationStatus
import app.hannun.core.testing.aChallengeCatalog
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class ChallengeLocalizerTest {
    @Test
    fun `production cannot expose a Japanese only published activity`() {
        val activity = aChallengeCatalog().activities.last()
        val english = activity.translations.getValue("en")
        val mixed = activity.copy(translations = mapOf("en" to english.copy(status = PublicationStatus.DRAFT), "ja" to english))
        ChallengeLocalizer.localize(mixed, AppLanguage.JA) shouldBe null
    }

    @Test
    fun `draft Japanese falls back as a whole activity with original stable choice IDs`() {
        val activity = aChallengeCatalog().activities.last()
        val japanese = activity.translations.getValue("en").copy(question = "いつ払いますか？", status = PublicationStatus.DRAFT)
        val bilingual = activity.copy(translations = activity.translations + ("ja" to japanese))
        val selected = ChallengeLocalizer.localize(bilingual, AppLanguage.JA)!!
        selected.language shouldBe AppLanguage.EN
        selected.fellBack shouldBe true
        selected.translation shouldBe activity.translations.getValue("en")
        selected.translation.choices.map { it.id } shouldBe listOf("before", "after")
        ChallengeLocalizer.localize(bilingual, AppLanguage.JA, preview = true)!!.translation shouldBe japanese
    }
}
