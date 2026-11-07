package app.hannun.app

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.rules.LocaleResolver
import java.util.Locale

internal fun Configuration.resolveAppLanguage(userChoice: AppLanguage? = null): AppLanguage =
    LocaleResolver.resolve(userChoice, (0 until locales.size()).mapNotNull { locales[it] })

/** Resource fallback must use the displayed language's plural rules without persisting an OS choice. */
internal fun Context.withAppResourceLocale(): Context {
    val configuration = resources.configuration
    val first = configuration.locales.get(0)
    // Keep Android's RTL pseudolocale intact for debug layout checks.
    if (first?.toLanguageTag() == "ar-XB") return this
    val language = configuration.resolveAppLanguage()
    val selected =
        (0 until configuration.locales.size())
            .mapNotNull { configuration.locales[it] }
            .firstOrNull { it.language == language.tag }
            ?: Locale.forLanguageTag(language.tag)
    if (first == selected) return this
    return createConfigurationContext(Configuration(configuration).apply { setLocales(LocaleList(selected)) })
}
