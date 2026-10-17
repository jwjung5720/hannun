package app.hannun.app

import android.content.res.Configuration
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.rules.LocaleResolver

internal fun Configuration.resolveAppLanguage(userChoice: AppLanguage? = null): AppLanguage =
    LocaleResolver.resolve(userChoice, (0 until locales.size()).mapNotNull { locales[it] })
