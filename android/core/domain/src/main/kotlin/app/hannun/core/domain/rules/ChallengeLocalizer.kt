package app.hannun.core.domain.rules

import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.ChallengeActivity
import app.hannun.core.domain.model.LocalizedChallenge
import app.hannun.core.domain.model.PublicationStatus

object ChallengeLocalizer {
    fun localize(
        activity: ChallengeActivity,
        language: AppLanguage,
        preview: Boolean = false,
    ): LocalizedChallenge? {
        if (!preview && activity.translations["en"]?.status != PublicationStatus.PUBLISHED) return null
        val preferred = activity.translations[language.tag]?.takeIf { preview || it.status == PublicationStatus.PUBLISHED }
        if (preferred != null) return LocalizedChallenge(activity, preferred, language, false)
        val english = activity.translations["en"]?.takeIf { preview || it.status == PublicationStatus.PUBLISHED } ?: return null
        return LocalizedChallenge(activity, english, AppLanguage.EN, language != AppLanguage.EN)
    }
}
