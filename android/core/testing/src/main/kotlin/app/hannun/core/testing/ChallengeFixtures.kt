package app.hannun.core.testing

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
import app.hannun.core.domain.port.ChallengeContentRepository

fun aChallengeCatalog(): ChallengeCatalog {
    val explanation =
        ChallengeTranslation(
            "Paying in advance",
            "Prepayment means paying first.",
            emptyList(),
            PublicationStatus.PUBLISHED,
            "test-only-reviewer",
            "2026-10-28",
        )
    val question =
        explanation.copy(
            question = "When do you pay?",
            choices =
                listOf(
                    ChallengeChoice("before", "Before eating", "Pay first."),
                    ChallengeChoice("after", "After eating", "Read the notice again."),
                ),
        )
    return ChallengeCatalog(
        "test-1",
        listOf(ChallengeTerm("prepay", "선불")),
        listOf(ChallengePrompt("notice", "선불", listOf(ChallengeFragment("prepay", 0, 2)))),
        listOf(
            ChallengeActivity("intro", 1, ChallengeKind.EXPLAIN, listOf("notice"), null, mapOf("en" to explanation)),
            ChallengeActivity("question", 1, ChallengeKind.ACTION, listOf("notice"), "before", mapOf("en" to question)),
        ),
        listOf(ChallengeLesson("payment", listOf("intro", "question"))),
    )
}

class FakeChallengeContentRepository(
    var value: ChallengeCatalog? = aChallengeCatalog(),
) : ChallengeContentRepository {
    override suspend fun catalog(version: String?): ChallengeCatalog? = value?.takeIf { version == null || it.version == version }
}
