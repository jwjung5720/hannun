package app.hannun.core.domain.model

data class AppSettings(
    val onboardingStep: Int = 0,
    val onboarded: Boolean = false,
    val selectedCategory: String = "ALL",
    val appLanguage: String? = null,
    val analyticsConsent: Boolean = false,
    val showJapaneseReading: Boolean = true,
)
