package app.hannun.core.domain.rules

import app.hannun.core.domain.model.ChallengeCatalog
import app.hannun.core.domain.model.ChallengeKind
import app.hannun.core.domain.model.PublicationStatus
import java.time.LocalDate

object ChallengeCatalogRules {
    fun requireValid(catalog: ChallengeCatalog) {
        require(catalog.version.matches(Regex("[a-zA-Z0-9._-]{1,80}")))
        require(!catalog.version.equals("manifest", ignoreCase = true))

        fun ids(
            values: List<String>,
            limit: Int,
        ) {
            require(values.size in 1..limit && values.distinct().size == values.size)
            require(values.all { it.matches(Regex("[a-z][a-z0-9_]{0,63}")) })
        }

        fun text(
            value: String,
            limit: Int,
        ) {
            require(value.isNotBlank() && value.length <= limit)
        }
        ids(catalog.terms.map { it.id }, 500)
        ids(catalog.prompts.map { it.id }, 2000)
        ids(catalog.activities.map { it.id }, 2000)
        ids(catalog.lessons.map { it.id }, 500)
        val terms = catalog.terms.associateBy { it.id }
        catalog.terms.forEach { text(it.korean, 80) }
        val prompts = catalog.prompts.associateBy { it.id }
        catalog.prompts.forEach { prompt ->
            text(prompt.korean, 500)
            require(prompt.fragments.size <= 50 && prompt.fragments.distinct().size == prompt.fragments.size)
            prompt.fragments.forEach { fragment ->
                val term = requireNotNull(terms[fragment.termId]) { "Unknown fragment term" }
                require(fragment.start >= 0 && fragment.end > fragment.start && fragment.end <= prompt.korean.length)
                require(prompt.korean.substring(fragment.start, fragment.end) == term.korean) { "Fragment text does not match term" }
                require(fragment.start == 0 || !Character.isLowSurrogate(prompt.korean[fragment.start]))
                require(fragment.end == prompt.korean.length || !Character.isLowSurrogate(prompt.korean[fragment.end]))
            }
        }
        catalog.activities.forEach { activity ->
            require(activity.revision > 0)
            ids(activity.promptIds, 5)
            require(activity.promptIds.all { it in prompts })
            require(activity.kind != ChallengeKind.COMPARE || activity.promptIds.size == 2)
            require(activity.translations.keys.all { it in setOf("en", "ja") } && "en" in activity.translations)
            val english = activity.translations.getValue("en")
            if (activity.translations.values.any { it.status == PublicationStatus.PUBLISHED }) {
                require(english.status == PublicationStatus.PUBLISHED) { "Published English fallback required" }
            }
            val choiceIds = english.choices.map { it.id }
            if (activity.kind == ChallengeKind.EXPLAIN) {
                require(choiceIds.isEmpty() && activity.correctChoiceId == null)
            } else {
                ids(choiceIds, 5)
                require(choiceIds.size >= 2 && activity.correctChoiceId in choiceIds)
            }
            activity.translations.values.forEach { translation ->
                text(translation.question, 800)
                text(translation.explanation, 1600)
                require(translation.choices.map { it.id } == choiceIds) { "Locale choice identity or order differs" }
                require(
                    translation.choices
                        .map { it.text }
                        .distinct()
                        .size == translation.choices.size,
                )
                translation.choices.forEach {
                    text(it.text, 500)
                    text(it.feedback, 800)
                }
                if (translation.status != PublicationStatus.DRAFT) {
                    text(requireNotNull(translation.reviewedBy), 100)
                    require(runCatching { LocalDate.parse(translation.reviewedAt) }.isSuccess) { "Missing or invalid review date" }
                }
            }
        }
        val activityIds = catalog.activities.map { it.id }.toSet()
        catalog.lessons.forEach { lesson ->
            ids(lesson.activityIds, 100)
            require(lesson.activityIds.all { it in activityIds })
        }
    }
}
