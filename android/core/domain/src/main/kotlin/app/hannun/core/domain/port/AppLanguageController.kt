package app.hannun.core.domain.port

import app.hannun.core.domain.model.AppLanguage

interface AppLanguageController {
    /** Applies the supported app language using the platform's persisted app-language facility. */
    suspend fun setLanguage(language: AppLanguage)
}
