package app.hannun.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import app.hannun.core.domain.port.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

typealias AppSettings = app.hannun.core.domain.model.AppSettings

class SettingsStore(
    private val dataStore: DataStore<Preferences>,
) : SettingsRepository {
    override val values: Flow<AppSettings> = dataStore.data.map(::decode)

    override suspend fun update(transform: (AppSettings) -> AppSettings) {
        dataStore.edit { preferences ->
            val next = transform(decode(preferences))
            preferences[ONBOARDING_STEP] = next.onboardingStep
            preferences[ONBOARDED] = next.onboarded
            preferences[SELECTED_CATEGORY] = next.selectedCategory
            val language = next.appLanguage
            if (language == null) preferences.remove(APP_LANGUAGE) else preferences[APP_LANGUAGE] = language
            preferences[ANALYTICS_CONSENT] = next.analyticsConsent
            preferences[SHOW_JAPANESE_READING] = next.showJapaneseReading
        }
    }

    private fun decode(preferences: Preferences) =
        AppSettings(
            preferences[ONBOARDING_STEP] ?: 0,
            preferences[ONBOARDED] ?: false,
            preferences[SELECTED_CATEGORY] ?: "ALL",
            preferences[APP_LANGUAGE],
            preferences[ANALYTICS_CONSENT] ?: false,
            preferences[SHOW_JAPANESE_READING] ?: true,
        )

    companion object {
        /** Create once per application process; the composition root owns the scope and instance. */
        fun open(
            context: Context,
            scope: CoroutineScope,
        ): SettingsStore =
            SettingsStore(
                PreferenceDataStoreFactory.create(
                    scope = scope,
                    produceFile = { context.applicationContext.preferencesDataStoreFile("settings") },
                ),
            )

        private val ONBOARDING_STEP = intPreferencesKey("onboarding_step")
        private val ONBOARDED = booleanPreferencesKey("onboarded")
        private val SELECTED_CATEGORY = stringPreferencesKey("selected_category")
        private val APP_LANGUAGE = stringPreferencesKey("app_language")
        private val ANALYTICS_CONSENT = booleanPreferencesKey("analytics_consent")
        private val SHOW_JAPANESE_READING = booleanPreferencesKey("show_japanese_reading")
    }
}
