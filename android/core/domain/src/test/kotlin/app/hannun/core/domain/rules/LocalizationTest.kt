package app.hannun.core.domain.rules

import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.CardTranslation
import app.hannun.core.domain.model.LocalizedContent
import app.hannun.core.domain.model.PublicationStatus
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.util.Locale

class LocalizationTest {
    @Test
    fun `L10N-01 through 05 resolve ordered locale list and explicit preference`() {
        LocaleResolver.resolve(null, listOf(Locale.forLanguageTag("ja-JP"))) shouldBe AppLanguage.JA
        LocaleResolver.resolve(null, listOf(Locale.forLanguageTag("en-GB"))) shouldBe AppLanguage.EN
        listOf("ko-KR", "fr", "zh-Hans").forEach {
            LocaleResolver.resolve(null, listOf(Locale.forLanguageTag(it))) shouldBe AppLanguage.EN
        }
        LocaleResolver.resolve(null, emptyList()) shouldBe AppLanguage.EN
        LocaleResolver.resolve(null, listOf(Locale.FRENCH, Locale.JAPANESE)) shouldBe AppLanguage.JA
        LocaleResolver.resolve(AppLanguage.EN, listOf(Locale.JAPANESE)) shouldBe AppLanguage.EN
    }

    private fun english() =
        CardTranslation(
            "Restroom",
            "Follow this sign.",
            "화장실 어디예요?",
            "Where is it?",
            "Lettering on a wall.",
            null,
            null,
            PublicationStatus.PUBLISHED,
        )

    @Test
    fun `L10N-12 missing Japanese falls back as one whole English card and returns one event`() {
        val events = mutableListOf<Pair<CardId, AppLanguage>>()
        val result =
            CardLocalizer.localize(CardId("restroom"), mapOf("en" to english()), AppLanguage.JA) { card, language ->
                events.add(card to language)
            }
        result shouldBe LocalizedContent(english(), AppLanguage.EN, true)
        events shouldBe listOf(CardId("restroom") to AppLanguage.JA)
    }

    @Test
    fun `L10N-13 Japanese draft is never displayed`() {
        val japaneseDraft = english().copy(meaning = "トイレ", status = PublicationStatus.DRAFT)
        val result = CardLocalizer.localize(CardId("restroom"), mapOf("en" to english(), "ja" to japaneseDraft), AppLanguage.JA)
        result.translation shouldBe english()
        result.fellBack shouldBe true
    }

    @Test
    fun `unpublished English cannot be used as fallback`() {
        runCatching {
            CardLocalizer.localize(CardId("restroom"), mapOf("en" to english().copy(status = PublicationStatus.DRAFT)), AppLanguage.JA)
        }.isFailure shouldBe true
    }
}
