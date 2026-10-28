package app.hannun.core.domain.model

import java.time.Instant

enum class ChallengeKind { EXPLAIN, COMPARE, ACTION }

data class ChallengeTerm(
    val id: String,
    val korean: String,
)

/** UTF-16 offsets in the exact, unnormalized Korean prompt, not coordinates in an image. */
data class ChallengeFragment(
    val termId: String,
    val start: Int,
    val end: Int,
)

data class ChallengePrompt(
    val id: String,
    val korean: String,
    val fragments: List<ChallengeFragment>,
)

data class ChallengeChoice(
    val id: String,
    val text: String,
    val feedback: String,
)

data class ChallengeTranslation(
    val question: String,
    val explanation: String,
    val choices: List<ChallengeChoice>,
    val status: PublicationStatus,
    val reviewedBy: String? = null,
    val reviewedAt: String? = null,
)

data class ChallengeActivity(
    val id: String,
    val revision: Int,
    val kind: ChallengeKind,
    val promptIds: List<String>,
    val correctChoiceId: String?,
    val translations: Map<String, ChallengeTranslation>,
)

data class ChallengeLesson(
    val id: String,
    val activityIds: List<String>,
)

data class ChallengeCatalog(
    val version: String,
    val terms: List<ChallengeTerm>,
    val prompts: List<ChallengePrompt>,
    val activities: List<ChallengeActivity>,
    val lessons: List<ChallengeLesson>,
)

data class LocalizedChallenge(
    val activity: ChallengeActivity,
    val translation: ChallengeTranslation,
    val language: AppLanguage,
    val fellBack: Boolean,
)

data class ChallengeSession(
    val id: String,
    val catalogVersion: String,
    val lessonId: String,
    val activityIds: List<String>,
    val cursor: Int,
    val startedAt: Instant,
) {
    init {
        require(id.isNotBlank() && catalogVersion.isNotBlank() && lessonId.isNotBlank())
        require(activityIds.isNotEmpty() && activityIds.all(String::isNotBlank) && activityIds.distinct().size == activityIds.size)
        require(cursor in 0..activityIds.size)
    }

    val completed: Boolean get() = cursor == activityIds.size
    val currentActivityId: String? get() = activityIds.getOrNull(cursor)
}

/** Acknowledging an explanation has both choiceId and correct null; it is never a scored answer. */
data class ChallengeAttempt(
    val id: String,
    val sessionId: String,
    val activityId: String,
    val choiceId: String?,
    val correct: Boolean?,
    val answeredAt: Instant,
) {
    init {
        require(listOf(id, sessionId, activityId).all(String::isNotBlank))
        require((choiceId == null) == (correct == null))
        require(choiceId == null || choiceId.isNotBlank())
    }
}

data class ChallengeView(
    val session: ChallengeSession,
    val current: LocalizedChallenge?,
    val attempt: ChallengeAttempt?,
    val scoredCount: Int,
    val correctCount: Int,
)
