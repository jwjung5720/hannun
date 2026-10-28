package app.hannun.core.data.challenge

import app.hannun.core.data.content.strictPackJson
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
import app.hannun.core.domain.rules.ChallengeCatalogRules
import org.json.JSONObject

internal fun JSONObject.challengeText(key: String): String = (get(key) as? String) ?: throw IllegalArgumentException("$key must be text")

internal fun JSONObject.challengeInt(key: String): Int {
    val value = get(key)
    require(value is Int) { "$key must be an integer" }
    return value
}

private fun JSONObject.rows(key: String): List<JSONObject> {
    val array = getJSONArray(key)
    require(array.length() <= 2000)
    return (0 until array.length()).map { array.getJSONObject(it) }
}

private fun JSONObject.strings(key: String): List<String> {
    val array = getJSONArray(key)
    require(array.length() <= 100)
    return (0 until array.length()).map { (array.get(it) as? String) ?: throw IllegalArgumentException("$key must contain strings") }
}

/** Runtime validation is also run by verifyChallenges; JSON Schema is not trusted on its own. */
class ChallengeCatalogParser {
    fun parse(bytes: ByteArray): ChallengeCatalog {
        require(bytes.size in 1..1_048_576)
        val root = strictPackJson(bytes, "challenge")
        require(root.challengeInt("schema_version") == 1)
        val provenance = root.getJSONObject("provenance")
        require(provenance.challengeText("kind") in setOf("editorial_draft", "editorial"))
        require(provenance.challengeText("attribution").isNotBlank())
        require(provenance.challengeText("rights_status") in setOf("pending_review", "cleared"))
        val catalog =
            ChallengeCatalog(
                root.challengeText("version"),
                root.rows("terms").map { ChallengeTerm(it.challengeText("id"), it.challengeText("korean")) },
                root.rows("prompts").map { prompt ->
                    ChallengePrompt(
                        prompt.challengeText("id"),
                        prompt.challengeText("korean"),
                        prompt.rows("fragments").map {
                            ChallengeFragment(it.challengeText("term_id"), it.challengeInt("start"), it.challengeInt("end"))
                        },
                    )
                },
                root.rows("activities").map { activity ->
                    val locales = activity.getJSONObject("l10n")
                    ChallengeActivity(
                        activity.challengeText("id"),
                        activity.challengeInt("revision"),
                        ChallengeKind.valueOf(activity.challengeText("kind")),
                        activity.strings("prompt_ids"),
                        if (activity.isNull("correct_choice_id")) null else activity.challengeText("correct_choice_id"),
                        locales.keys().asSequence().associateWith { tag ->
                            val text = locales.getJSONObject(tag)
                            ChallengeTranslation(
                                text.challengeText("question"),
                                text.challengeText("explanation"),
                                text.rows("choices").map {
                                    ChallengeChoice(it.challengeText("id"), it.challengeText("text"), it.challengeText("feedback"))
                                },
                                PublicationStatus.valueOf(text.challengeText("status").uppercase(java.util.Locale.ROOT)),
                                if (text.has("reviewed_by")) text.challengeText("reviewed_by") else null,
                                if (text.has("reviewed_at")) text.challengeText("reviewed_at") else null,
                            )
                        },
                    )
                },
                root.rows("lessons").map { ChallengeLesson(it.challengeText("id"), it.strings("activity_ids")) },
            )
        ChallengeCatalogRules.requireValid(catalog)
        if (catalog.activities.any { activity -> activity.translations.values.any { it.status != PublicationStatus.DRAFT } }) {
            require(provenance.challengeText("kind") == "editorial" && provenance.challengeText("rights_status") == "cleared")
        }
        return catalog
    }
}
