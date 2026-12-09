package app.hannun.core.l10n

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class LocalizationValidatorTest {
    @Test
    fun `valid dates padded integers escaped percent and explicit literal percent remain supported`() {
        val en = strings(text("line", "On %2\$tF: %1\$02d%%"))
        val ja = strings(text("line", "%2\$tF：%1\$02d%%"))
        validator.validate(en, ja).size shouldBe 0
        validator
            .validate(
                strings("""<string name="literal" formatted="false">100% ready</string>"""),
                strings("""<string name="literal" formatted="false">100%準備完了</string>"""),
            ).size shouldBe 0
    }

    @Test
    fun `keys can move between XML files while cross-file duplicates still fail`() {
        val en = listOf(strings(text("hello", "Hello")), strings(text("bye", "Bye")))
        val ja = listOf(strings(text("hello", "こんにちは") + text("bye", "またね")))
        validator.validate(en, ja).size shouldBe 0
        validator.validate(en + en.first(), ja).any { it.rule == "L10N-06" } shouldBe true
    }

    @Test
    fun `invalid or incomplete format strings cannot pass merely because both locales repeat the same mistake`() {
        listOf("%1\$q", "%1\$+s", "%1\$.2d", "%1\$", "%1\$999999999d").forEach { token ->
            validator
                .validate(strings(text("line", "Value $token")), strings(text("line", "値：$token")))
                .any { it.rule == "L10N-07" } shouldBe true
        }
    }

    @Test
    fun `length budgets warn without turning natural localized copy into a translation error`() {
        val bounded = LocalizationValidator(englishBudgets = mapOf("action" to 8), japaneseBudgets = mapOf("action" to 4))
        val en = strings(text("action", "Keep learning"))
        val ja = strings(text("action", "学習を続ける"))
        bounded.validate(en, ja).size shouldBe 0
        bounded.warnings(listOf(en), listOf(ja)).count { it.rule == "LENGTH" } shouldBe 2
    }

    private val validator =
        LocalizationValidator(
            terms = mapOf("learn_again" to mapOf("en" to "Again", "ja" to "もう一度")),
            forbiddenJapanese = listOf(Regex("あなた"), Regex("[\\uFF61-\\uFF9F]"), Regex("セッション")),
        )

    private fun strings(body: String) = "<resources>$body</resources>"

    private fun text(
        key: String,
        value: String,
    ) = """<string name="$key">$value</string>"""

    @Test
    fun `L10N-06 localized keys must match except explicitly untranslatable artwork`() {
        val en = strings(text("title", "Hello") + """<string name="brand" translatable="false">hannun.</string>""")
        validator.validate(en, strings(text("title", "こんにちは"))).size shouldBe 0
        validator.validate(en, strings(text("other", "こんにちは"))).any { it.rule == "L10N-06" } shouldBe true
    }

    @Test
    fun `L10N-07 indexed arguments may reorder but their type and repeated count cannot change`() {
        val en = strings(text("line", "%1\$d signs from %2\$s"))
        validator.validate(en, strings(text("line", "%2\$sから%1\$d枚"))).size shouldBe 0
        validator.validate(en, strings(text("line", "%1\$s枚"))).any { it.rule == "L10N-07" } shouldBe true
        validator.validate(en, strings(text("line", "%1\$d枚、%1\$d枚：%2\$s"))).any { it.rule == "L10N-07" } shouldBe true
        validator.validate(strings(text("line", "%d signs")), strings(text("line", "%d枚"))).any { it.rule == "L10N-07" } shouldBe true
    }

    @Test
    fun `L10N-08 English needs one and other while Japanese needs only other`() {
        val en =
            strings(
                """<plurals name="count"><item quantity="one">%1${'$'}d sign</item><item quantity="other">%1${'$'}d signs</item></plurals>""",
            )
        val ja = strings("""<plurals name="count"><item quantity="other">%1${'$'}d枚</item></plurals>""")
        validator.validate(en, ja).size shouldBe 0
        validator.validate(en.replace("quantity=\"one\"", "quantity=\"few\""), ja).any { it.rule == "L10N-08" } shouldBe true
    }

    @Test
    fun `L10N-09 identical Japanese copy requires an explicit key exception`() {
        val xml = strings(text("action", "Continue"))
        validator.validate(xml, xml).any { it.rule == "L10N-09" } shouldBe true
        LocalizationValidator(identicalAllowlist = setOf("action")).validate(xml, xml).size shouldBe 0
    }

    @Test
    fun `L10N-10 fixed rating terminology cannot drift across screens`() {
        val en = strings(text("learn_again", "Again"))
        validator.validate(en, strings(text("learn_again", "再試行"))).any { it.rule == "L10N-10" } shouldBe true
        validator.validate(en, strings(text("learn_again", "もう一度"))).size shouldBe 0
    }

    @Test
    fun `L10N-11 Japanese avoids direct you halfwidth katakana and session jargon`() {
        listOf("あなたの学習", "ｶｰﾄﾞ", "セッションを開始").forEach { value ->
            validator.validate(strings(text("line", "Learning")), strings(text("line", value))).any { it.rule == "L10N-11" } shouldBe true
        }
    }

    @Test
    fun `duplicate resource keys and resource kinds cannot hide a broken translation`() {
        validator
            .validate(strings(text("line", "Hello") + text("line", "Hi")), strings(text("line", "こんにちは")))
            .any { it.rule == "L10N-06" } shouldBe true
        validator
            .validate(
                strings(text("line", "Hello")),
                strings("""<plurals name="line"><item quantity="other">こんにちは</item></plurals>"""),
            ).any { it.rule == "L10N-06" } shouldBe true
    }

    @Test
    fun `malformed or externally resolving XML is rejected without fetching anything`() {
        validator.validate("<resources>", strings("")).any { it.rule == "XML" } shouldBe true
        val external = """<!DOCTYPE resources SYSTEM "https://example.invalid/never-fetch.dtd"><resources/>"""
        validator.validate(external, strings("")).any { it.rule == "XML" } shouldBe true
    }
}
