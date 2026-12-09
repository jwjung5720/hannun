package app.hannun.core.domain.rules

import app.hannun.core.domain.model.AppLanguage
import java.util.Locale

object LocaleResolver {
    fun resolve(
        userChoice: AppLanguage?,
        systemLocales: List<Locale>,
    ): AppLanguage =
        userChoice ?: systemLocales.firstNotNullOfOrNull { locale ->
            AppLanguage.entries.find { it.tag == locale.language }
        } ?: AppLanguage.EN
}
