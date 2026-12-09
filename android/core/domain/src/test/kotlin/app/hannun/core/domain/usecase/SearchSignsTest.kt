package app.hannun.core.domain.usecase

import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.CardTranslation
import app.hannun.core.domain.model.Category
import app.hannun.core.domain.model.ContentCard
import app.hannun.core.domain.model.FocusRegion
import app.hannun.core.domain.model.LocalizedCard
import app.hannun.core.domain.model.LocalizedContent
import app.hannun.core.domain.model.PublicationStatus
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class SearchSignsTest {
    private fun sign(
        id: String,
        korean: String,
        meaning: String,
        category: Category = Category.DAILY,
    ): LocalizedCard {
        val translation =
            CardTranslation(meaning, "Find this at the station", "어디예요?", "Where is it?", "Sign", null, "トイレ", PublicationStatus.PUBLISHED)
        return LocalizedCard(
            ContentCard(
                CardId(id),
                1,
                category,
                korean,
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

    private val signs = listOf(sign("toilet", "화장실", "Restroom"), sign("exit", "출구", "Exit", Category.TRANSPORT))

    @Test
    fun `travel search matches Korean translation example and normalized Japanese reading`() {
        val search = SearchSigns()
        search(signs, "  ＲＥＳＴＲＯＯＭ  ").map { it.card.id.value } shouldBe listOf("toilet")
        search(signs, "화장실") shouldBe listOf(signs[0])
        search(signs, "exit STATION") shouldBe listOf(signs[1])
        search(signs, "Where is it") shouldBe signs
        search(signs, "ﾄｲﾚ") shouldBe signs
    }

    @Test
    fun `category and all query terms apply together without changing order or content`() {
        val search = SearchSigns()
        search(signs, "", Category.TRANSPORT) shouldBe listOf(signs[1])
        search(signs, "restroom", Category.TRANSPORT) shouldBe emptyList()
        search(signs, "restroom exit") shouldBe emptyList()
        search(signs, " ") shouldBe signs
        signs[0].content.translation.meaning shouldBe "Restroom"
    }
}
