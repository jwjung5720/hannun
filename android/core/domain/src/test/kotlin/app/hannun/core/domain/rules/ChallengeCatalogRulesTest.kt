package app.hannun.core.domain.rules

import app.hannun.core.domain.model.ChallengeActivity
import app.hannun.core.domain.model.ChallengeCatalog
import app.hannun.core.domain.model.ChallengeChoice
import app.hannun.core.domain.model.ChallengeFragment
import app.hannun.core.domain.model.ChallengeKind
import app.hannun.core.domain.model.ChallengeLesson
import app.hannun.core.domain.model.ChallengePrompt
import app.hannun.core.domain.model.ChallengeTerm
import app.hannun.core.domain.model.ChallengeTranslation
import app.hannun.core.domain.model.PublicationStatus
import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class ChallengeCatalogRulesTest {
    @Test
    fun `published Japanese requires a published English fallback`() {
        val source = catalog()
        val activity = source.activities.single()
        val japanese =
            activity.translations.getValue("ja").copy(
                status = PublicationStatus.PUBLISHED,
                reviewedBy = "test-only-reviewer",
                reviewedAt = "2026-10-28",
            )
        assertThrows(IllegalArgumentException::class.java) {
            ChallengeCatalogRules.requireValid(
                source.copy(
                    activities =
                        listOf(
                            activity.copy(
                                translations =
                                    activity.translations + ("ja" to japanese),
                            ),
                        ),
                ),
            )
        }
    }

    private fun catalog(): ChallengeCatalog {
        val text =
            ChallengeTranslation(
                "When do you pay?",
                "Pay before your meal.",
                listOf(
                    ChallengeChoice("before", "Before eating", "Pay first."),
                    ChallengeChoice("after", "After eating", "That would be postpayment."),
                ),
                PublicationStatus.DRAFT,
            )
        return ChallengeCatalog(
            "challenge-1",
            listOf(ChallengeTerm("prepay", "선불")),
            listOf(ChallengePrompt("notice", "계산은 선불입니다", listOf(ChallengeFragment("prepay", 4, 6)))),
            listOf(
                ChallengeActivity(
                    "pay",
                    1,
                    ChallengeKind.ACTION,
                    listOf("notice"),
                    "before",
                    mapOf(
                        "en" to text,
                        "ja" to text.copy(question = "いつ払いますか？"),
                    ),
                ),
            ),
            listOf(ChallengeLesson("payment", listOf("pay"))),
        )
    }

    @Test
    fun `valid editorial catalog is accepted`() {
        assertDoesNotThrow { ChallengeCatalogRules.requireValid(catalog()) }
    }

    @Test
    fun `missing references and duplicate identifiers are rejected`() {
        val source = catalog()
        listOf(
            source.copy(terms = source.terms + source.terms),
            source.copy(prompts = emptyList()),
            source.copy(activities = source.activities + source.activities),
            source.copy(lessons = listOf(ChallengeLesson("payment", listOf("absent")))),
            source.copy(lessons = listOf(ChallengeLesson("payment", listOf("pay", "pay")))),
        ).forEach { invalid -> assertThrows(IllegalArgumentException::class.java) { ChallengeCatalogRules.requireValid(invalid) } }
    }

    @Test
    fun `wrong fragment position and unknown answer are rejected`() {
        val source = catalog()
        val activity = source.activities.single()
        listOf(
            source.copy(prompts = listOf(source.prompts.single().copy(fragments = listOf(ChallengeFragment("prepay", 0, 2))))),
            source.copy(activities = listOf(activity.copy(correctChoiceId = "absent"))),
            source.copy(activities = listOf(activity.copy(kind = ChallengeKind.COMPARE))),
            source.copy(activities = listOf(activity.copy(kind = ChallengeKind.EXPLAIN))),
        ).forEach { invalid -> assertThrows(IllegalArgumentException::class.java) { ChallengeCatalogRules.requireValid(invalid) } }
    }

    @Test
    fun `locale choices must have identical stable IDs and real review metadata`() {
        val source = catalog()
        val activity = source.activities.single()
        val text = activity.translations.getValue("ja")
        listOf(
            text.copy(choices = text.choices.take(1)),
            text.copy(choices = listOf(text.choices.first(), text.choices.first())),
            text.copy(status = PublicationStatus.PUBLISHED),
            text.copy(status = PublicationStatus.REVIEWED, reviewedBy = "reviewer", reviewedAt = "not-a-date"),
        ).forEach { invalid ->
            assertThrows(IllegalArgumentException::class.java) {
                ChallengeCatalogRules.requireValid(
                    source.copy(
                        activities =
                            listOf(
                                activity.copy(
                                    translations =
                                        activity.translations + ("ja" to invalid),
                                ),
                            ),
                    ),
                )
            }
        }
    }
}
