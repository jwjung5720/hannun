package app.hannun.feature.home

import androidx.lifecycle.ViewModel
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.Card
import app.hannun.core.domain.model.Category
import app.hannun.core.domain.model.CategoryFilter
import app.hannun.core.domain.model.SessionId
import app.hannun.core.domain.model.SessionMode
import app.hannun.core.domain.port.AnalyticsTracker
import app.hannun.core.domain.port.ContentRepository
import app.hannun.core.domain.port.SettingsRepository
import app.hannun.core.domain.result.DomainResult
import app.hannun.core.domain.usecase.GetHomeSummary
import app.hannun.core.domain.usecase.HomeSummary
import app.hannun.core.domain.usecase.ResumeSession
import app.hannun.core.domain.usecase.SessionError
import app.hannun.core.domain.usecase.StartCommand
import app.hannun.core.domain.usecase.StartError
import app.hannun.core.domain.usecase.StartSession
import app.hannun.core.domain.usecase.reportAnalytics
import app.hannun.core.domain.usecase.startedAnalytics
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

enum class HomeError { STORAGE, CONTENT, EMPTY, UNAVAILABLE }

data class HomeState(
    val category: CategoryFilter = CategoryFilter.All,
    val summary: HomeSummary? = null,
    val busy: Boolean = false,
    val navigating: Boolean = false,
    val pendingMode: SessionMode? = null,
    val error: HomeError? = null,
)

sealed interface HomeIntent {
    data class SelectCategory(
        val filter: CategoryFilter,
    ) : HomeIntent

    data class Start(
        val mode: SessionMode,
    ) : HomeIntent

    data object Refresh : HomeIntent

    data object Resume : HomeIntent

    data object ConfirmNew : HomeIntent

    data object DismissConfirmation : HomeIntent

    data object ClearError : HomeIntent
}

data class OpenLearning(
    val sessionId: SessionId,
)

class HomeViewModel(
    private val settings: SettingsRepository,
    private val content: ContentRepository,
    private val language: AppLanguage,
    private val summary: GetHomeSummary,
    private val start: StartSession,
    private val resume: ResumeSession,
    private val scope: CoroutineScope,
    private val analytics: AnalyticsTracker? = null,
    private val telemetryLanguage: () -> AppLanguage = { language },
) : ViewModel(scope) {
    private val mutableState = MutableStateFlow(HomeState())
    val state: StateFlow<HomeState> = mutableState
    private val navigation = Channel<OpenLearning>(Channel.BUFFERED)
    val effects = navigation.receiveAsFlow()
    private var cards = emptyList<Card>()
    private var version = ""

    init {
        accept(HomeIntent.Refresh)
    }

    fun accept(intent: HomeIntent) {
        val before = state.value
        if (before.busy || (before.navigating && intent != HomeIntent.Refresh)) return
        when (intent) {
            HomeIntent.DismissConfirmation -> mutableState.value = before.copy(pendingMode = null)
            HomeIntent.ClearError -> mutableState.value = before.copy(error = null)
            HomeIntent.Refresh -> work { reload() }
            is HomeIntent.SelectCategory -> {
                if (before.pendingMode != null || before.summary == null) return
                work {
                    settings.update { it.copy(selectedCategory = intent.filter.storageKey()) }
                    reload()
                }
            }
            is HomeIntent.Start -> {
                if (before.summary == null || before.pendingMode != null) return
                // StartSession repeats this check atomically; another caller may create a session.
                if (before.summary.resume != null) {
                    mutableState.value = before.copy(pendingMode = intent.mode, error = null)
                } else {
                    work { begin(intent.mode, false) }
                }
            }
            HomeIntent.ConfirmNew -> before.pendingMode?.let { mode -> work { begin(mode, true) } }
            HomeIntent.Resume -> {
                val session = before.summary?.resume?.session ?: return
                work {
                    when (val result = resume(session.id, availableCardIds = cards.mapTo(HashSet()) { it.id })) {
                        is DomainResult.Ok -> navigate(result.value.session.id)
                        is DomainResult.Err -> {
                            if (result.error == SessionError.StorageFailure) {
                                mutableState.value = state.value.copy(error = HomeError.STORAGE)
                            } else if (reload()) {
                                mutableState.value = state.value.copy(error = HomeError.UNAVAILABLE)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun work(action: suspend () -> Unit) {
        mutableState.value = state.value.copy(busy = true, navigating = false, error = null)
        scope.launch {
            try {
                action()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                mutableState.value = state.value.copy(error = HomeError.STORAGE)
            } finally {
                mutableState.value = state.value.copy(busy = false)
            }
        }
    }

    private suspend fun reload(): Boolean {
        val saved = settings.values.first()
        val filter =
            Category.entries
                .firstOrNull { it.name == saved.selectedCategory }
                ?.let { CategoryFilter.Only(it) } ?: CategoryFilter.All
        try {
            val catalog = content.catalog(language)
            cards = catalog.cards.map { Card(it.card.id, it.card.category) }
            version = catalog.version
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            mutableState.value = state.value.copy(error = HomeError.CONTENT)
            return false
        }
        return when (val result = summary(cards, filter)) {
            is DomainResult.Ok -> {
                mutableState.value = HomeState(category = filter, summary = result.value, busy = true)
                true
            }
            is DomainResult.Err -> {
                mutableState.value = state.value.copy(error = HomeError.STORAGE)
                false
            }
        }
    }

    private suspend fun begin(
        mode: SessionMode,
        replace: Boolean,
    ) {
        when (val result = start(StartCommand(mode, state.value.category, cards, null, version, replace))) {
            is DomainResult.Ok -> {
                scope.reportAnalytics(analytics, result.value.session.startedAnalytics(telemetryLanguage()))
                navigate(result.value.session.id)
            }
            is DomainResult.Err ->
                when (result.error) {
                    is StartError.ActiveSessionExists -> {
                        if (reload()) {
                            mutableState.value =
                                if (state.value.summary?.resume != null) {
                                    state.value.copy(pendingMode = mode)
                                } else {
                                    state.value.copy(error = HomeError.UNAVAILABLE)
                                }
                        }
                    }
                    StartError.NothingToStudy -> mutableState.value = state.value.copy(error = HomeError.EMPTY, pendingMode = null)
                    StartError.StorageFailure -> mutableState.value = state.value.copy(error = HomeError.STORAGE)
                }
        }
    }

    private suspend fun navigate(id: SessionId) {
        mutableState.value = state.value.copy(navigating = true, pendingMode = null)
        navigation.send(OpenLearning(id))
    }
}

private fun CategoryFilter.storageKey(): String =
    when (this) {
        CategoryFilter.All -> "ALL"
        is CategoryFilter.Only -> category.name
    }
