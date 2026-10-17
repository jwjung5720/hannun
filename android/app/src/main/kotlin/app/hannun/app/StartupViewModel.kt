package app.hannun.app

import androidx.lifecycle.ViewModel
import app.hannun.core.domain.port.ContentRepository
import app.hannun.core.domain.port.SettingsRepository
import app.hannun.core.domain.usecase.RecoverSessions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

enum class StartupFailure { STORAGE, CONTENT }

sealed interface StartupState {
    data object Loading : StartupState

    data object Onboarding : StartupState

    data object Home : StartupState

    data class Failed(
        val reason: StartupFailure,
    ) : StartupState
}

class StartupViewModel(
    private val settings: SettingsRepository,
    private val recover: RecoverSessions,
    private val content: ContentRepository,
    private val scope: CoroutineScope,
) : ViewModel(scope) {
    private val mutableState = MutableStateFlow<StartupState>(StartupState.Loading)
    val state: StateFlow<StartupState> = mutableState
    private var work: Job? = null

    init {
        retry()
    }

    fun retry() {
        if (work?.isActive == true) return
        mutableState.value = StartupState.Loading
        work =
            scope.launch {
                var stage = StartupFailure.STORAGE
                try {
                    val saved = settings.values.first()
                    recover()
                    stage = StartupFailure.CONTENT
                    content.version()
                    mutableState.value = if (saved.onboarded) StartupState.Home else StartupState.Onboarding
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    mutableState.value = StartupState.Failed(stage)
                }
            }
    }
}
