package app.hannun.core.domain.usecase

import app.hannun.core.domain.CurrentTime
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.ChallengeAttempt
import app.hannun.core.domain.model.ChallengeCatalog
import app.hannun.core.domain.model.ChallengeKind
import app.hannun.core.domain.model.ChallengeSession
import app.hannun.core.domain.model.ChallengeView
import app.hannun.core.domain.port.ChallengeContentRepository
import app.hannun.core.domain.port.ChallengeStore
import app.hannun.core.domain.port.ChallengeTransaction
import app.hannun.core.domain.port.IdGenerator
import app.hannun.core.domain.result.DomainResult
import app.hannun.core.domain.rules.ChallengeCatalogRules
import app.hannun.core.domain.rules.ChallengeLocalizer
import app.hannun.core.domain.rules.ChallengeProgressRules
import kotlinx.coroutines.CancellationException

enum class ChallengeError { STORAGE, CONTENT, UNAVAILABLE, STALE, INVALID_CHOICE, ALREADY_ANSWERED }

data class ChallengeAnswer(
    val sessionId: String,
    val activityId: String,
    val attemptId: String,
    val choiceId: String?,
)

class ChallengeEngine(
    private val store: ChallengeStore,
    private val content: ChallengeContentRepository,
    private val ids: IdGenerator,
    private val time: CurrentTime,
) {
    suspend fun resumeLatest(language: AppLanguage): DomainResult<ChallengeView, ChallengeError> =
        guardStorage(ChallengeError.STORAGE) {
            val id = store.transaction { it.latestSession()?.id } ?: return@guardStorage DomainResult.Err(ChallengeError.UNAVAILABLE)
            load(id, language)
        }

    suspend fun start(
        lessonId: String,
        language: AppLanguage,
    ): DomainResult<ChallengeView, ChallengeError> {
        val catalog = readCatalog() ?: return DomainResult.Err(ChallengeError.CONTENT)
        val lesson = catalog.lessons.firstOrNull { it.id == lessonId } ?: return DomainResult.Err(ChallengeError.UNAVAILABLE)
        val activities = catalog.activities.associateBy { it.id }
        if (lesson.activityIds.any { ChallengeLocalizer.localize(activities.getValue(it), language, content.previewsAllowed) == null }) {
            return DomainResult.Err(ChallengeError.UNAVAILABLE)
        }
        return guardStorage(ChallengeError.STORAGE) {
            store.transaction { tx ->
                val session = ChallengeSession(ids.newId(), catalog.version, lesson.id, lesson.activityIds.toList(), 0, time.now())
                if (tx.session(session.id) != null) return@transaction DomainResult.Err(ChallengeError.STALE)
                tx.saveSession(session)
                DomainResult.Ok(view(session, catalog, emptyList(), language))
            }
        }
    }

    suspend fun load(
        sessionId: String,
        language: AppLanguage,
    ): DomainResult<ChallengeView, ChallengeError> =
        withSession(
            sessionId,
            language,
        ) { tx, session, catalog -> DomainResult.Ok(view(session, catalog, tx.attempts(session.id), language)) }

    suspend fun answer(
        command: ChallengeAnswer,
        language: AppLanguage,
    ): DomainResult<ChallengeView, ChallengeError> =
        withSession(command.sessionId, language) { tx, session, catalog ->
            if (session.currentActivityId != command.activityId) return@withSession DomainResult.Err(ChallengeError.STALE)
            val activity = catalog.activities.first { it.id == command.activityId }
            val choices =
                activity.translations
                    .getValue("en")
                    .choices
                    .map { it.id }
            if (command.attemptId.isBlank() ||
                (activity.kind == ChallengeKind.EXPLAIN && command.choiceId != null) ||
                (activity.kind != ChallengeKind.EXPLAIN && command.choiceId !in choices)
            ) {
                return@withSession DomainResult.Err(ChallengeError.INVALID_CHOICE)
            }
            val attempts = tx.attempts(session.id)
            val previous = attempts.firstOrNull { it.activityId == command.activityId }
            if (previous != null) {
                if (previous.id != command.attemptId || previous.choiceId != command.choiceId) {
                    return@withSession DomainResult.Err(ChallengeError.ALREADY_ANSWERED)
                }
                return@withSession DomainResult.Ok(view(session, catalog, attempts, language))
            }
            val attempt =
                ChallengeAttempt(
                    command.attemptId,
                    session.id,
                    activity.id,
                    command.choiceId,
                    command.choiceId?.let { it == activity.correctChoiceId },
                    time.now(),
                )
            tx.insertAttempt(attempt)
            DomainResult.Ok(view(session, catalog, attempts + attempt, language))
        }

    suspend fun advance(
        sessionId: String,
        activityId: String,
        language: AppLanguage,
    ): DomainResult<ChallengeView, ChallengeError> =
        withSession(sessionId, language) { tx, session, catalog ->
            val attempts = tx.attempts(session.id)
            if (session.currentActivityId != activityId || attempts.none { it.activityId == activityId }) {
                return@withSession DomainResult.Err(ChallengeError.STALE)
            }
            val next = session.copy(cursor = session.cursor + 1)
            tx.saveSession(next)
            DomainResult.Ok(view(next, catalog, attempts, language))
        }

    private suspend fun readCatalog(version: String? = null): ChallengeCatalog? =
        try {
            content.catalog(version)?.takeIf { version == null || it.version == version }?.also(ChallengeCatalogRules::requireValid)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }

    private suspend fun withSession(
        sessionId: String,
        language: AppLanguage,
        action: suspend (ChallengeTransaction, ChallengeSession, ChallengeCatalog) -> DomainResult<ChallengeView, ChallengeError>,
    ): DomainResult<ChallengeView, ChallengeError> =
        guardStorage(ChallengeError.STORAGE) {
            store.transaction { tx ->
                val session = tx.session(sessionId) ?: return@transaction DomainResult.Err(ChallengeError.UNAVAILABLE)
                val catalog = readCatalog(session.catalogVersion) ?: return@transaction DomainResult.Err(ChallengeError.CONTENT)
                val lesson = catalog.lessons.firstOrNull { it.id == session.lessonId }
                val activities = catalog.activities.associateBy { it.id }
                if (lesson?.activityIds != session.activityIds ||
                    session.activityIds.any {
                        ChallengeLocalizer.localize(activities.getValue(it), language, content.previewsAllowed) ==
                            null
                    }
                ) {
                    return@transaction DomainResult.Err(ChallengeError.CONTENT)
                }
                action(tx, session, catalog)
            }
        }

    private fun view(
        session: ChallengeSession,
        catalog: ChallengeCatalog,
        attempts: List<ChallengeAttempt>,
        language: AppLanguage,
    ): ChallengeView {
        ChallengeProgressRules.requireConsistent(session, catalog, attempts)
        val current = session.currentActivityId?.let { id -> catalog.activities.first { it.id == id } }
        return ChallengeView(
            session,
            current?.let { requireNotNull(ChallengeLocalizer.localize(it, language, content.previewsAllowed)) },
            attempts.firstOrNull { it.activityId == session.currentActivityId },
            attempts.count { it.correct != null },
            attempts.count { it.correct == true },
        )
    }
}
