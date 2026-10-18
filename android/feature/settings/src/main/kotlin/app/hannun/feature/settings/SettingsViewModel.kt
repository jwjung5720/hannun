package app.hannun.feature.settings

import androidx.lifecycle.ViewModel
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.AppSettings
import app.hannun.core.domain.port.AnalyticsTracker
import app.hannun.core.domain.port.ContentRepository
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
    val notice: SettingsNotice? = null,
    val error: SettingsError? = null,
    val packVersion: String? = null,
    val publishedCount: Int? = null,
)

class SettingsViewModel(
    private val settings: SettingsRepository,
    private val content: ContentRepository,
    private val analytics: AnalyticsTracker,
    private val resetter: ProgressResetter,
    private val language: AppLanguage,
    private val scope: CoroutineScope,
) : ViewModel(scope) {
    private val mutableState = MutableStateFlow(SettingsState())
    val state: StateFlow<SettingsState> = mutableState
    private var preferencesJob: Job? = null
    private var metadataJob: Job? = null
    private var retry: SettingsIntent? = null

    init {
        load()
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
            SettingsIntent.RequestReset -> mutableState.value = state.value.copy(confirmReset = true, notice = null, error = null)
            SettingsIntent.CancelReset -> mutableState.value = state.value.copy(confirmReset = false)
            SettingsIntent.ConfirmReset ->
                if (state.value.confirmReset) {
                    work(intent) {
                        resetter.resetProgress()
                        mutableState.value = state.value.copy(notice = SettingsNotice.RESET_DONE)
                    }
                }
            is SettingsIntent.Consent -> if (!state.value.confirmReset) work(intent) { analytics.setConsent(intent.enabled) }
        }
    }

    private fun work(
        intent: SettingsIntent,
        action: suspend () -> Unit,
    ) {
        retry = null
        mutableState.value = state.value.copy(busy = true, confirmReset = false, error = null, notice = null)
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
        metadataJob =
            scope.launch {
                try {
                    val version = content.version()
                    val count = content.cards(language).size
                    mutableState.value = state.value.copy(packVersion = version, publishedCount = count)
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
