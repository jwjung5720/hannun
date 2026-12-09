package app.hannun.feature.settings

import androidx.lifecycle.ViewModel
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.AppSettings
import app.hannun.core.domain.model.ContentUpdateState
import app.hannun.core.domain.port.AnalyticsTracker
import app.hannun.core.domain.port.AppLanguageController
import app.hannun.core.domain.port.ContentRepository
import app.hannun.core.domain.port.ContentUpdater
import app.hannun.core.domain.port.ProgressResetter
import app.hannun.core.domain.port.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

enum class SettingsNotice { RESET_DONE }

enum class SettingsError { PREFERENCES, RESET, CONTENT }

sealed interface SettingsIntent {
    data object CheckUpdates : SettingsIntent

    data object RequestLanguage : SettingsIntent

    data object CancelLanguage : SettingsIntent

    data class ChooseLanguage(
        val language: AppLanguage,
    ) : SettingsIntent

    data class JapaneseReading(
        val enabled: Boolean,
    ) : SettingsIntent

    data object RequestReset : SettingsIntent

    data object CancelReset : SettingsIntent

    data object ConfirmReset : SettingsIntent

    data object Retry : SettingsIntent

    data object DismissNotice : SettingsIntent

    data class Consent(
        val enabled: Boolean,
    ) : SettingsIntent
}

data class SettingsState(
    val settings: AppSettings? = null,
    val loading: Boolean = true,
    val busy: Boolean = false,
    val confirmReset: Boolean = false,
    val chooseLanguage: Boolean = false,
    val notice: SettingsNotice? = null,
    val error: SettingsError? = null,
    val packVersion: String? = null,
    val publishedCount: Int? = null,
    val update: ContentUpdateState = ContentUpdateState.Idle,
)

class SettingsViewModel(
    private val settings: SettingsRepository,
    private val content: ContentRepository,
    private val analytics: AnalyticsTracker,
    private val resetter: ProgressResetter,
    private val language: AppLanguage,
    private val scope: CoroutineScope,
    private val languageController: AppLanguageController,
    private val updater: ContentUpdater? = null,
) : ViewModel(scope) {
    private val mutableState = MutableStateFlow(SettingsState())
    val state: StateFlow<SettingsState> = mutableState
    private var preferencesJob: Job? = null
    private var metadataJob: Job? = null
    private var retry: SettingsIntent? = null
    private var updateJob: Job? = null

    init {
        load()
        updater?.let { updates ->
            scope.launch {
                updates.state.collect {
                    mutableState.value = state.value.copy(update = it)
                    if (it is ContentUpdateState.Updated) loadMetadata()
                }
            }
        }
    }

    fun accept(intent: SettingsIntent) {
        if (state.value.busy) return
        if (intent == SettingsIntent.Retry) {
            val failed = retry
            retry = null
            if (failed == null) {
                load()
            } else {
                if (failed == SettingsIntent.ConfirmReset) mutableState.value = state.value.copy(confirmReset = true)
                if (failed is SettingsIntent.ChooseLanguage) mutableState.value = state.value.copy(chooseLanguage = true)
                accept(failed)
            }
            return
        }
        if (intent == SettingsIntent.DismissNotice) {
            mutableState.value = state.value.copy(notice = null)
            return
        }
        if (state.value.loading || state.value.settings == null) return
        when (intent) {
            SettingsIntent.CheckUpdates ->
                if (!state.value.confirmReset && !state.value.chooseLanguage && updateJob?.isActive != true) {
                    updateJob = scope.launch { updater?.check() }
                }
            SettingsIntent.RequestLanguage -> if (!state.value.confirmReset) mutableState.value = state.value.copy(chooseLanguage = true)
            SettingsIntent.CancelLanguage -> mutableState.value = state.value.copy(chooseLanguage = false)
            is SettingsIntent.ChooseLanguage ->
                if (state.value.chooseLanguage) {
                    work(
                        intent,
                    ) { languageController.setLanguage(intent.language) }
                }
            is SettingsIntent.JapaneseReading ->
                if (!state.value.confirmReset && !state.value.chooseLanguage) {
                    work(intent) {
                        settings.update { it.copy(showJapaneseReading = intent.enabled) }
                    }
                }
            SettingsIntent.RequestReset ->
                if (!state.value.chooseLanguage) {
                    mutableState.value =
                        state.value.copy(confirmReset = true, notice = null, error = null)
                }
            SettingsIntent.CancelReset -> mutableState.value = state.value.copy(confirmReset = false)
            SettingsIntent.ConfirmReset ->
                if (state.value.confirmReset) {
                    work(intent) {
                        resetter.resetProgress()
                        mutableState.value = state.value.copy(notice = SettingsNotice.RESET_DONE)
                    }
                }
            is SettingsIntent.Consent ->
                if (!state.value.confirmReset &&
                    !state.value.chooseLanguage
                ) {
                    work(intent) { analytics.setConsent(intent.enabled) }
                }
        }
    }

    private fun work(
        intent: SettingsIntent,
        action: suspend () -> Unit,
    ) {
        retry = null
        mutableState.value = state.value.copy(busy = true, confirmReset = false, chooseLanguage = false, error = null, notice = null)
        scope.launch {
            try {
                action()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                retry = intent
                mutableState.value =
                    state.value.copy(error = if (intent == SettingsIntent.ConfirmReset) SettingsError.RESET else SettingsError.PREFERENCES)
            } finally {
                mutableState.value = state.value.copy(busy = false)
            }
        }
    }

    private fun load() {
        mutableState.value = state.value.copy(loading = true, error = null)
        preferencesJob?.cancel()
        metadataJob?.cancel()
        preferencesJob =
            scope.launch {
                try {
                    settings.values.collect { mutableState.value = state.value.copy(settings = it, loading = false) }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    mutableState.value = state.value.copy(loading = false)
                    backgroundError(SettingsError.PREFERENCES)
                }
            }
        loadMetadata()
    }

    private fun loadMetadata() {
        metadataJob?.cancel()
        metadataJob =
            scope.launch {
                try {
                    val catalog = content.catalog(language)
                    mutableState.value = state.value.copy(packVersion = catalog.version, publishedCount = catalog.cards.size)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    backgroundError(SettingsError.CONTENT)
                }
            }
    }

    private fun backgroundError(error: SettingsError) {
        // Optional refresh failures must not relabel an actionable foreground failure or its retry.
        if (state.value.error == null && !state.value.busy && state.value.notice == null) {
            retry = null
            mutableState.value = state.value.copy(error = error)
        }
    }
}
