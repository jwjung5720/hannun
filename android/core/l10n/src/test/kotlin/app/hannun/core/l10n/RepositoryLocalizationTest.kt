package app.hannun.core.l10n

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path

class RepositoryLocalizationTest {
    @Test
    fun `glossary rejects review jargon without rejecting the distinct preview word`() {
        val root = Path.of(requireNotNull(System.getProperty("hannun.androidRoot")))
        val policy = GlossaryPolicy.parse(Files.readString(root.parent.resolve("l10n/glossary.yaml")))
        policy.forbiddenJapanese.any { it.containsMatchIn("レビューを開始") } shouldBe true
        policy.forbiddenJapanese.any { it.containsMatchIn("プレビューを開く") } shouldBe false
    }

    @Test
    fun `repository resource catalogs pass every localization policy`() {
        val root = Path.of(requireNotNull(System.getProperty("hannun.androidRoot")))
        val verifier = RepositoryLocalizationVerifier(root, root.parent.resolve("l10n"))
        val issues = verifier.verify()
        val report = root.resolve("core/l10n/build/reports/localization.txt")
        Files.createDirectories(report.parent)
        Files.writeString(
            report,
            "오류 ${issues.size}개, 길이 경고 ${verifier.warnings.size}개\n" + (issues + verifier.warnings).joinToString("\n"),
        )
        check(issues.isEmpty()) { issues.joinToString("\n") }
    }

    @Test
    fun `glossary parsing rejects missing locales unknown fields and duplicate concepts`() {
        val valid = "again:\n  en: Again\n  ja: もう一度\n  keys: learn_again,result_again\n"
        GlossaryPolicy.parse(valid).terms["learn_again"] shouldBe mapOf("en" to "Again", "ja" to "もう一度")
        listOf("again:\n  en: Again\n", valid + valid, valid + "  typo: bad\n").forEach { invalid ->
            var rejected = false
            try {
                GlossaryPolicy.parse(invalid)
            } catch (_: IllegalArgumentException) {
                rejected = true
            }
            rejected shouldBe true
        }
    }
}
