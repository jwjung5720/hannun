package app.hannun.core.domain.usecase

import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.SignTranslation
import app.hannun.core.domain.model.TranslationModelRequired
import app.hannun.core.domain.port.SignTranslator
import app.hannun.core.domain.result.DomainResult
import kotlinx.coroutines.CancellationException

enum class TranslationError { INVALID_TEXT, MODEL_REQUIRED, UNAVAILABLE }

class TranslateSignText(
    private val translator: SignTranslator,
) {
    suspend operator fun invoke(
        text: String,
        language: AppLanguage,
        allowDownload: Boolean = false,
    ): DomainResult<SignTranslation, TranslationError> {
        val source = text.trim()
        if (source.isBlank() || source.length > MAX_TEXT) return DomainResult.Err(TranslationError.INVALID_TEXT)
        return try {
            val translated = translator.translate(source, language, allowDownload).trim()
            if (translated.isBlank()) {
                DomainResult.Err(TranslationError.UNAVAILABLE)
            } else {
                DomainResult.Ok(SignTranslation(source, translated, language))
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: TranslationModelRequired) {
            DomainResult.Err(TranslationError.MODEL_REQUIRED)
        } catch (_: Exception) {
            DomainResult.Err(TranslationError.UNAVAILABLE)
        }
    }

    companion object {
        const val MAX_TEXT = 2000
    }
}
