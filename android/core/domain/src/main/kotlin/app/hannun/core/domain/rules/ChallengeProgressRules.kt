package app.hannun.core.domain.rules

import app.hannun.core.domain.model.ChallengeAttempt
import app.hannun.core.domain.model.ChallengeCatalog
import app.hannun.core.domain.model.ChallengeKind
import app.hannun.core.domain.model.ChallengeSession

/** Refuse inconsistent restored progress without deleting or silently advancing any rows. */
object ChallengeProgressRules {
    fun requireConsistent(
        session: ChallengeSession,
        catalog: ChallengeCatalog,
        attempts: List<ChallengeAttempt>,
    ) {
        val byActivity = attempts.associateBy { it.activityId }
        require(byActivity.size == attempts.size && attempts.map { it.id }.distinct().size == attempts.size)
        require(session.activityIds.take(session.cursor).all { it in byActivity })
        val allowed = session.activityIds.take((session.cursor + 1).coerceAtMost(session.activityIds.size)).toSet()
        attempts.forEach { attempt ->
            require(attempt.sessionId == session.id && attempt.activityId in allowed)
            val activity = catalog.activities.first { it.id == attempt.activityId }
            if (activity.kind == ChallengeKind.EXPLAIN) {
                require(attempt.choiceId == null && attempt.correct == null)
            } else {
                require(
                    attempt.choiceId in
                        activity.translations
                            .getValue("en")
                            .choices
                            .map { it.id },
                )
                require(attempt.correct == (attempt.choiceId == activity.correctChoiceId))
            }
        }
    }
}
