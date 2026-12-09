package app.hannun.core.domain.usecase

import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.TranslationModelRequired
import app.hannun.core.domain.port.SignTranslator
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class TranslateSignTextTest {
    @Test fun `unknown Korean text is translated without a catalog and keeps its target language`(): Unit =
        runTest {
            var received = ""
            val useCase =
                TranslateSignText(
                    SignTranslator { text, language, download ->
                        received = text
                        language shouldBe AppLanguage.JA
                        download shouldBe false
                        "営業時間"
                    },
                )
            val result = useCase("  영업시간  ", AppLanguage.JA).valueOrNull()!!
            received shouldBe "영업시간"
            result.source shouldBe "영업시간"
            result.text shouldBe "営業時間"
            result.language shouldBe AppLanguage.JA
        }

    @Test fun `blank and oversized text never reaches translation adapter`(): Unit =
        runTest {
            var calls = 0
            val useCase =
                TranslateSignText(
                    SignTranslator { _, _, _ ->
                        calls++
                        "unused"
                    },
                )
            useCase(" \n", AppLanguage.EN).errorOrNull() shouldBe TranslationError.INVALID_TEXT
            useCase("가".repeat(TranslateSignText.MAX_TEXT + 1), AppLanguage.EN).errorOrNull() shouldBe TranslationError.INVALID_TEXT
            calls shouldBe 0
        }

    @Test fun `missing model requires explicit download and retry uses permission`(): Unit =
        runTest {
            val useCase =
                TranslateSignText(
                    SignTranslator { _, _, download ->
                        if (!download) throw TranslationModelRequired()
                        "Opening hours"
                    },
                )
            useCase("영업시간", AppLanguage.EN).errorOrNull() shouldBe TranslationError.MODEL_REQUIRED
            useCase("영업시간", AppLanguage.EN, true).valueOrNull()!!.text shouldBe "Opening hours"
        }

    @Test fun `failure and empty output are not presented as a meaning`(): Unit =
        runTest {
            TranslateSignText(SignTranslator { _, _, _ -> error("offline") })("입구", AppLanguage.EN)
                .errorOrNull() shouldBe TranslationError.UNAVAILABLE
            TranslateSignText(SignTranslator { _, _, _ -> " " })("입구", AppLanguage.EN)
                .errorOrNull() shouldBe TranslationError.UNAVAILABLE
        }

    @Test fun `cancellation propagates instead of becoming a translation error`(): Unit =
        runTest {
            val useCase = TranslateSignText(SignTranslator { _, _, _ -> throw CancellationException() })
            assertThrows<CancellationException> { useCase("입구", AppLanguage.EN) }
        }
}
