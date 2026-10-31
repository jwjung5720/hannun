package app.hannun.feature.challenge

import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.ChallengeCatalog
import app.hannun.core.domain.model.ChallengeKind
import app.hannun.core.domain.model.ChallengePrompt
import app.hannun.core.domain.model.ChallengeView
import app.hannun.core.domain.model.PublicationStatus
import app.hannun.core.domain.port.ChallengeContentRepository
import app.hannun.core.domain.rules.ChallengeCatalogRules
import app.hannun.core.domain.rules.ChallengeLocalizer
import kotlinx.coroutines.CancellationException

enum class ChallengeUiError { STORAGE, CONTENT, UNAVAILABLE, MISSING }

/** UTF-16 range in the exact Korean text. */
data class ChallengeHighlight(
    val start: Int,
    val end: Int,
)

data class ChallengeSign(
    val korean: String,
    val highlights: List<ChallengeHighlight>,
)

/** [korean] choices are sign text and must be shown and announced as Korean, not as the UI language. */
data class ChallengeOptionUi(
    val id: String,
    val text: String,
    val korean: Boolean,
    val highlights: List<ChallengeHighlight>,
)

/** Exists only after the answer was saved, so nothing here can leak before a choice is made. */
data class ChallengeOutcome(
    val selectedChoiceId: String?,
    val correctChoiceId: String?,
    val correct: Boolean?,
    val feedback: String?,
    val explanation: String,
)

data class ChallengeActivityUi(
    val sessionId: String,
    val lessonId: String,
    val activityId: String,
    val kind: ChallengeKind,
    val index: Int,
    val total: Int,
    val question: String,
    val signs: List<ChallengeSign>,
    val choices: List<ChallengeOptionUi>,
    /** Teaching text of an explanation step; always null for scored questions. */
    val explanation: String?,
    val outcome: ChallengeOutcome?,
    val language: AppLanguage,
    val fellBack: Boolean,
    val draft: Boolean,
) {
    val answered: Boolean get() = outcome != null
    val last: Boolean get() = index == total - 1
}

data class ChallengeLessonOption(
    val id: String,
    val terms: List<String>,
    val activityCount: Int,
    val scoredCount: Int,
    val draft: Boolean,
)

data class ChallengeResumeOption(
    val sessionId: String,
    val lessonId: String,
    val position: Int,
    val total: Int,
)

data class ChallengeSummary(
    val sessionId: String,
    val lessonId: String,
    val scored: Int,
    val correct: Int,
)

data class ChallengeState(
    val loading: Boolean = true,
    val busy: Boolean = false,
    val lessons: List<ChallengeLessonOption> = emptyList(),
    val resume: ChallengeResumeOption? = null,
    val activity: ChallengeActivityUi? = null,
    val summary: ChallengeSummary? = null,
    val error: ChallengeUiError? = null,
    val canRetry: Boolean = false,
) {
    /** A failed save keeps its exact request; only retrying it may continue. */
    val locked: Boolean get() = busy || (error == ChallengeUiError.STORAGE && canRetry)
}

/** True only when this build's content gate lets at least one lesson start; never throws for bad content. */
suspend fun ChallengeContentRepository.hasStartableLessons(language: AppLanguage): Boolean =
    try {
        catalog()?.let { ChallengeUiMapper.lessons(it, language, previewsAllowed).isNotEmpty() } ?: false
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        false
    }

internal object ChallengeUiMapper {
    fun lessons(
        catalog: ChallengeCatalog,
        language: AppLanguage,
        previews: Boolean,
    ): List<ChallengeLessonOption> {
        ChallengeCatalogRules.requireValid(catalog)
        val activities = catalog.activities.associateBy { it.id }
        val prompts = catalog.prompts.associateBy { it.id }
        val terms = catalog.terms.associateBy { it.id }
        return catalog.lessons.mapNotNull { lesson ->
            val localized = lesson.activityIds.map { ChallengeLocalizer.localize(activities.getValue(it), language, previews) }
            if (localized.any { it == null }) return@mapNotNull null
            val termIds =
                lesson.activityIds
                    .flatMap { activities.getValue(it).promptIds }
                    .flatMap { prompts.getValue(it).fragments }
                    .map { it.termId }
                    .distinct()
            ChallengeLessonOption(
                lesson.id,
                termIds.map { terms.getValue(it).korean }.distinct(),
                lesson.activityIds.size,
                lesson.activityIds.count { activities.getValue(it).kind != ChallengeKind.EXPLAIN },
                localized.any { it!!.translation.status != PublicationStatus.PUBLISHED },
            )
        }
    }

    fun activity(
        view: ChallengeView,
        catalog: ChallengeCatalog,
    ): ChallengeActivityUi? {
        val current = view.current ?: return null
        val activity = current.activity
        val translation = current.translation
        val explain = activity.kind == ChallengeKind.EXPLAIN
        val answered = view.attempt != null
        val reveal = explain || answered
        val prompts = activity.promptIds.map { id -> catalog.prompts.first { it.id == id } }
        val promptByText = prompts.associateBy { it.korean }
        val choices =
            translation.choices.map { choice ->
                val sign = promptByText[choice.text]
                ChallengeOptionUi(choice.id, choice.text, sign != null, if (reveal && sign != null) sign.highlights() else emptyList())
            }
        val shownAsChoice = choices.filter { it.korean }.map { it.text }.toSet()
        val outcome =
            view.attempt?.let { attempt ->
                ChallengeOutcome(
                    attempt.choiceId,
                    activity.correctChoiceId,
                    attempt.correct,
                    translation.choices.firstOrNull { it.id == attempt.choiceId }?.feedback,
                    translation.explanation,
                )
            }
        return ChallengeActivityUi(
            view.session.id,
            view.session.lessonId,
            activity.id,
            activity.kind,
            view.session.cursor,
            view.session.activityIds.size,
            translation.question,
            prompts
                .filter { it.korean !in shownAsChoice }
                .map { ChallengeSign(it.korean, if (reveal) it.highlights() else emptyList()) },
            choices,
            if (explain) translation.explanation else null,
            outcome,
            current.language,
            current.fellBack,
            translation.status != PublicationStatus.PUBLISHED,
        )
    }

    private fun ChallengePrompt.highlights() = fragments.sortedBy { it.start }.map { ChallengeHighlight(it.start, it.end) }
}
