package app.hannun.core.data

import app.hannun.core.data.content.AssetPackSource
import app.hannun.core.data.content.DirectoryPackSource
import app.hannun.core.data.content.PackContentRepository
import app.hannun.core.data.content.PackLoader
import app.hannun.core.data.content.PackSource
import app.hannun.core.data.content.PackValidator
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.PublicationStatus
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.security.MessageDigest

@RunWith(ContractRunner::class)
@Config(sdk = [35])
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
class ContentRepositoryTest {
    @Test
    fun `verifyContent validates all ten bundled cards with runtime validator`(): Unit =
        runBlocking {
            val source = DirectoryPackSource(File(requireNotNull(System.getProperty("hannun.contentRoot"))))
            source.read("cards.json", PackValidator.MAX_FILE).contains('\r'.code.toByte()) shouldBe false
            val pack = PackLoader(source, PackValidator(1), Dispatchers.IO).load()
            pack.cards.size shouldBe 10
            pack.cards.all { it.translations.keys.containsAll(listOf("en", "ja")) } shouldBe true
            pack.cards.all { it.translations.getValue("ja").status == PublicationStatus.DRAFT } shouldBe true
        }

    @Test
    fun `asset loader validates bundle and excludes unsigned drafts from learner catalog`(): Unit =
        runBlocking {
            val loader = PackLoader(AssetPackSource(RuntimeEnvironment.getApplication().assets), PackValidator(1), Dispatchers.IO)
            val repository = PackContentRepository(loader)
            repository.version() shouldBe "base-1"
            repository.cards(AppLanguage.EN) shouldBe emptyList()
            repository.cards(AppLanguage.JA) shouldBe emptyList()
        }

    @Test
    fun `published catalog excludes withdrawn cards and emits one event per whole card fallback`(): Unit =
        runBlocking {
            val directory = DirectoryPackSource(File(requireNotNull(System.getProperty("hannun.contentRoot"))))
            val cards = JSONObject(directory.read("cards.json", PackValidator.MAX_FILE).toString(Charsets.UTF_8))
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
            val manifest = JSONObject(directory.read("manifest.json", PackValidator.MAX_MANIFEST).toString(Charsets.UTF_8))
            manifest.getJSONArray("withdrawn").put("restroom")
            manifest
                .getJSONObject("files")
                .getJSONObject("cards.json")
                .put("size", cardBytes.size)
                .put("sha256", MessageDigest.getInstance("SHA-256").digest(cardBytes).joinToString("") { "%02x".format(it) })
            val overrides = mapOf("cards.json" to cardBytes, "manifest.json" to manifest.toString().toByteArray())
            val events = mutableListOf<String>()
            val source =
                object : PackSource {
                    override fun read(
                        path: String,
                        limit: Long,
                    ): ByteArray = overrides[path] ?: directory.read(path, limit)
                }
            val repository = PackContentRepository(PackLoader(source, PackValidator(1), Dispatchers.IO)) { id, _ -> events.add(id.value) }
            val localized = repository.cards(AppLanguage.JA)
            localized.size shouldBe 9
            localized.none { it.card.id.value == "restroom" } shouldBe true
            localized.all { it.content.language == AppLanguage.EN && it.content.fellBack } shouldBe true
            events shouldBe localized.map { it.card.id.value }
        }
}
