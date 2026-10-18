package app.hannun.app

import app.hannun.core.data.content.AssetPackSource
import app.hannun.core.data.content.PackSource
import app.hannun.core.data.content.PackValidator
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.testing.RecordingLogger
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.security.MessageDigest

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ContentWiringTest {
    @Test
    fun `installed file media URIs reach the image loader without a bundled asset prefix`() {
        val path = "file:///data/user/0/app.hannun/files/packs/update-2/photos/test.webp"
        AppContainer().imageModel(path) shouldBe path
    }

    @Test
    fun `runtime wiring accepts missing Japanese coverage and falls back to English`(): Unit =
        runBlocking {
            val context = RuntimeEnvironment.getApplication()
            val original = AssetPackSource(context.assets)
            val cards = JSONObject(original.read("cards.json", PackValidator.MAX_FILE).toString(Charsets.UTF_8))
            val rows = cards.getJSONArray("cards")
            repeat(rows.length()) { index ->
                rows
                    .getJSONObject(index)
                    .getJSONObject("l10n")
                    .getJSONObject("en")
                    .put("status", "published")
                    .put("reviewed_by", "test-only-reviewer")
                    .put("reviewed_at", "2026-10-17")
            }
            val cardBytes = cards.toString().toByteArray()
            val manifest = JSONObject(original.read("manifest.json", PackValidator.MAX_MANIFEST).toString(Charsets.UTF_8))
            manifest.put("locales", JSONArray().put("en").put("ja"))
            manifest
                .getJSONObject("files")
                .getJSONObject("cards.json")
                .put("size", cardBytes.size)
                .put("sha256", MessageDigest.getInstance("SHA-256").digest(cardBytes).joinToString("") { "%02x".format(it) })
            val overrides = mapOf("cards.json" to cardBytes, "manifest.json" to manifest.toString().toByteArray())
            val source =
                object : PackSource {
                    override fun read(
                        path: String,
                        limit: Long,
                    ): ByteArray = overrides[path] ?: original.read(path, limit)
                }
            val logger = RecordingLogger()
            val root = AppContainer(context = context, contentSource = source, logger = logger)
            val result = root.content.cards(AppLanguage.JA)
            result.size shouldBe 10
            result.all { it.content.language == AppLanguage.EN && it.content.fellBack } shouldBe true
            logger.entries.size shouldBe 10
        }
}
