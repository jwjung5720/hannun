package app.hannun.feature.challenge

import androidx.lifecycle.ViewModel
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.ChallengeCatalog
import app.hannun.core.domain.model.ChallengeKind
import app.hannun.core.domain.model.ChallengeView
import app.hannun.core.domain.port.ChallengeContentRepository
import app.hannun.core.domain.port.IdGenerator
import app.hannun.core.domain.result.DomainResult
import app.hannun.core.domain.usecase.ChallengeAnswer
import app.hannun.core.domain.usecase.ChallengeEngine
import app.hannun.core.domain.usecase.ChallengeError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed interface ChallengeIntent {
    data class Start(
        val lessonId: String,
    ) : ChallengeIntent

    data class Choose(
        val choiceId: String,
    ) : ChallengeIntent

    data object Resume : ChallengeIntent

    /** Confirms an explanation step; it is recorded without a choice and never scored. */
    data object Acknowledge : ChallengeIntent

    data object Next : ChallengeIntent

    data object Retry : ChallengeIntent

    /** Leaves the current challenge (it stays saved) or its summary and shows the lesson list. */
    data object Lessons : ChallengeIntent
}

/**
 * Sign challenges are separate from card reviews: nothing here touches the SRS.
 * The language is display only, so it is not part of the ViewModel key.
 */
class ChallengeViewModel(
    private val engine: ChallengeEngine,
    private val content: ChallengeContentRepository,
    private val ids: IdGenerator,
    language: AppLanguage,
    private val scope: CoroutineScope,
) : ViewModel(scope) {
    private val mutableState = MutableStateFlow(ChallengeState())
    val state: StateFlow<ChallengeState> = mutableState
    private var language = language
    private var shownLanguage = language
    private val catalogs = mutableMapOf<String, ChallengeCatalog>()
    private var retry: (suspend () -> Unit)? = null

    init {
        launchAction { refreshLessons() }
    }

    fun accept(intent: ChallengeIntent) {
        val current = state.value
        if (current.busy) return
        if (intent == ChallengeIntent.Retry) {
            val action = retry ?: return
            launchAction(action)
            return
        }
        // Leaving stays possible after a failed save: nothing was written, and the challenge stays resumable.
        if (current.locked && intent != ChallengeIntent.Lessons) return
        val activity = current.activity
        when (intent) {
            is ChallengeIntent.Start -> launchAction { start(intent.lessonId) }
            ChallengeIntent.Resume -> current.resume?.let { resume -> launchAction { open(resume.sessionId) } }
            is ChallengeIntent.Choose -> {
                if (activity == null || activity.answered || activity.kind == ChallengeKind.EXPLAIN) return
                if (activity.choices.none { it.id == intent.choiceId }) return
                val command = ChallengeAnswer(activity.sessionId, activity.activityId, ids.newId(), intent.choiceId)
                launchAction { submit(command) }
            }
            ChallengeIntent.Acknowledge -> {
                if (activity == null || activity.answered || activity.kind != ChallengeKind.EXPLAIN) return
                val command = ChallengeAnswer(activity.sessionId, activity.activityId, ids.newId(), null)
                launchAction { submit(command) }
            }
            ChallengeIntent.Next -> {
                if (activity == null || !activity.answered) return
                launchAction { advance(activity.sessionId, activity.activityId) }
            }
            ChallengeIntent.Lessons -> {
                if (activity == null && current.summary == null) return
                mutableState.value = current.copy(activity = null, summary = null)
                clearError()
                launchAction { refreshLessons() }
            }
            ChallengeIntent.Retry -> Unit
        }
    }

    fun updateLanguage(next: AppLanguage) {
        if (next == language) return
        language = next
        if (!state.value.busy) launchAction { relocalize() }
    }

    private fun launchAction(action: suspend () -> Unit) {
        mutableState.value = state.value.copy(busy = true)
        scope.launch {
            try {
                action()
                // A language change that arrived during the save is applied to its result.
                while (shownLanguage != language) relocalize()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                fail(ChallengeUiError.CONTENT) { refreshLessons() }
            } finally {
                mutableState.value = state.value.copy(busy = false, loading = false)
            }
        }
    }

    private suspend fun relocalize() {
        val target = language
        val activity = state.value.activity
        val summary = state.value.summary
        when {
            activity != null -> open(activity.sessionId, keepError = true)
            summary == null -> refreshLessons(keepError = true)
        }
        shownLanguage = target
    }

    private suspend fun refreshLessons(keepError: Boolean = false) {
        val target = language
        val lessons =
            try {
                content.catalog()?.let { ChallengeUiMapper.lessons(it, target, content.previewsAllowed) } ?: emptyList()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
        val latest = engine.resumeLatest(target)
        val resume =
            latest.valueOrNull()?.takeUnless { it.session.completed }?.let {
                ChallengeResumeOption(it.session.id, it.session.lessonId, it.session.cursor, it.session.activityIds.size)
            }
        mutableState.value = state.value.copy(lessons = lessons ?: emptyList(), resume = resume, loading = false)
        when {
            latest.errorOrNull() == ChallengeError.STORAGE -> fail(ChallengeUiError.STORAGE) { refreshLessons() }
            lessons == null -> fail(ChallengeUiError.CONTENT) { refreshLessons() }
            // The saved record is kept; it cannot be shown with the content that is installed now.
            latest.errorOrNull() == ChallengeError.CONTENT -> fail(ChallengeUiError.CONTENT, retryable = false)
            !keepError -> clearError()
        }
        shownLanguage = target
    }

    private suspend fun start(lessonId: String) {
        val target = language
        when (val started = engine.start(lessonId, target)) {
            is DomainResult.Ok -> show(started.value, target)
            is DomainResult.Err ->
                when (started.error) {
                    ChallengeError.STORAGE -> fail(ChallengeUiError.STORAGE) { start(lessonId) }
                    else -> {
                        refreshLessons()
                        fail(ChallengeUiError.UNAVAILABLE, retryable = false)
                    }
                }
        }
    }

    private suspend fun open(
        sessionId: String,
        keepError: Boolean = false,
    ) {
        val target = language
        handle(engine.load(sessionId, target), target, keepError) { open(sessionId) }
    }

    private suspend fun submit(command: ChallengeAnswer) {
        // Retrying re-sends the identical request so a commit that was reported as failed is not duplicated.
        val target = language
        handle(engine.answer(command, target), target) { submit(command) }
    }

    private suspend fun advance(
        sessionId: String,
        activityId: String,
    ) {
        val target = language
        handle(engine.advance(sessionId, activityId, target), target) { advance(sessionId, activityId) }
    }

    private suspend fun handle(
        result: DomainResult<ChallengeView, ChallengeError>,
        requested: AppLanguage,
        keepError: Boolean = false,
        again: suspend () -> Unit,
    ) {
        when (result) {
            is DomainResult.Ok -> show(result.value, requested, keepError)
            is DomainResult.Err ->
                when (result.error) {
                    ChallengeError.STORAGE -> fail(ChallengeUiError.STORAGE, again = again)
                    ChallengeError.CONTENT -> fail(ChallengeUiError.CONTENT, again = again)
                    ChallengeError.UNAVAILABLE -> {
                        mutableState.value = state.value.copy(activity = null, summary = null)
                        fail(ChallengeUiError.MISSING, retryable = false)
                        refreshLessons(keepError = true)
                    }
                    // Another tap or an older request already moved on: show what is saved.
                    ChallengeError.STALE, ChallengeError.ALREADY_ANSWERED, ChallengeError.INVALID_CHOICE ->
                        state.value.activity?.let { activity -> open(activity.sessionId) }
                }
        }
    }

    private suspend fun show(
        view: ChallengeView,
        requested: AppLanguage,
        keepError: Boolean = false,
    ) {
        val catalog = catalog(view.session.catalogVersion)
        if (catalog == null) {
            fail(ChallengeUiError.CONTENT) { open(view.session.id) }
            return
        }
        // The language this view was localized in; a newer switch is applied by launchAction afterwards.
        shownLanguage = requested
        mutableState.value =
            if (view.session.completed) {
                state.value.copy(
                    activity = null,
                    resume = null,
                    summary = ChallengeSummary(view.session.id, view.session.lessonId, view.scoredCount, view.correctCount),
                )
            } else {
                state.value.copy(activity = ChallengeUiMapper.activity(view, catalog), summary = null)
            }
        if (!keepError) clearError()
    }

    /** Prompts come from the exact version the session started with, never from a newer catalog. */
    private suspend fun catalog(version: String): ChallengeCatalog? =
        catalogs[version] ?: try {
            content.catalog(version)?.takeIf { it.version == version }?.also { catalogs[version] = it }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }

    private fun fail(
        error: ChallengeUiError,
        retryable: Boolean = true,
        again: (suspend () -> Unit)? = null,
    ) {
        retry = if (retryable) again else null
        mutableState.value = state.value.copy(error = error, canRetry = retry != null)
    }

    private fun clearError() {
        retry = null
        mutableState.value = state.value.copy(error = null, canRetry = false)
    }
}
