package app.hannun.feature.onboarding

import androidx.lifecycle.ViewModel
import app.hannun.core.domain.port.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class OnboardingState(
    val step: Int = 0,
    val loading: Boolean = true,
    val saving: Boolean = false,
    val finished: Boolean = false,
    val saveFailed: Boolean = false,
    val loadFailed: Boolean = false,
)

class OnboardingViewModel(
    private val settings: SettingsRepository,
    private val scope: CoroutineScope,
    private val replay: Boolean = false,
    private val onCompleted: () -> Unit = {},
) : ViewModel(scope) {
    private val mutableState = MutableStateFlow(OnboardingState())
    val state: StateFlow<OnboardingState> = mutableState
    private var readWork: Job? = null

    init {
        load()
    }

    fun load() {
        if (readWork?.isActive == true || state.value.saving) return
        mutableState.value = mutableState.value.copy(loading = true, saveFailed = false, loadFailed = false)
        readWork =
            scope.launch {
                try {
                    val saved = settings.values.first()
                    mutableState.value =
                        OnboardingState(
                            step = if (replay) 0 else saved.onboardingStep.coerceIn(0, 2),
                            loading = false,
                            finished =
                                saved.onboarded && !replay,
                        )
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    mutableState.value = mutableState.value.copy(loading = false, loadFailed = true)
                }
            }
    }

    fun next() = move(if (state.value.step == 2) 2 else state.value.step + 1, state.value.step == 2)

    fun back() {
        if (state.value.step > 0) move(state.value.step - 1, false)
    }

    fun skip() = move(state.value.step, true)

    private fun move(
        step: Int,
        finish: Boolean,
    ) {
        val before = state.value
        if (before.loading || before.loadFailed || before.saving || before.finished) return
        mutableState.value = before.copy(saving = true, saveFailed = false)
        scope.launch {
            try {
                settings.update { it.copy(onboardingStep = step, onboarded = it.onboarded || finish) }
                mutableState.value = before.copy(step = step, finished = finish, saving = false, saveFailed = false)
                if (finish && !replay) onCompleted()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                mutableState.value = before.copy(saving = false, saveFailed = true)
            }
        }
    }
}
