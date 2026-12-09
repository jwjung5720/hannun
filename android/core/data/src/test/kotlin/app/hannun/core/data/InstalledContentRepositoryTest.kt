package app.hannun.core.data

import app.hannun.core.data.content.DirectoryPackSource
import app.hannun.core.data.content.InstalledContentRepository
import app.hannun.core.data.content.InstalledPackStore
import app.hannun.core.data.content.PackArchiveDescriptor
import app.hannun.core.data.content.PackValidator
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.testing.SequentialIdGenerator
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.net.URI
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(ContractRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class InstalledContentRepositoryTest {
    @get:Rule val temporary = TemporaryFolder()
    private val bundle get() = DirectoryPackSource(File(requireNotNull(System.getProperty("hannun.contentRoot"))))
    private val store by lazy {
        InstalledPackStore(File(temporary.root, "packs"), bundle, PackValidator(1), Dispatchers.IO, SequentialIdGenerator("repo"))
    }

    /** Test-only publication and revision changes; bundled assets are read-only. */
    private suspend fun install(
        revision: Int,
        withdraw: String? = null,
    ) {
        val version = "update-$revision"
        val manifest = JSONObject(bundle.read("manifest.json", PackValidator.MAX_MANIFEST).toString(Charsets.UTF_8))
        val rows = JSONObject(bundle.read("cards.json", PackValidator.MAX_FILE).toString(Charsets.UTF_8))
        val cards = rows.getJSONArray("cards")
        repeat(cards.length()) { index ->
            val row = cards.getJSONObject(index)
            row.put("revision", revision)
            listOf("en", "ja").forEach { language ->
                row
                    .getJSONObject("l10n")
                    .getJSONObject(language)
                    .put("status", "published")
                    .put("reviewed_by", "test-only-reviewer")
                    .put("reviewed_at", "2026-10-18")
                    .put("meaning", if (language == "ja") "日本語 $version" else "English $version")
            }
        }
        val bytes = rows.toString().toByteArray()
        manifest.put("pack_version", version).put("locales", JSONArray().put("en").put("ja"))
        if (withdraw != null) manifest.getJSONArray("withdrawn").put(withdraw)
        manifest
            .getJSONObject("files")
            .getJSONObject("cards.json")
            .put("size", bytes.size)
            .put("sha256", digest(bytes))
        val zip = temporary.newFile()
        ZipOutputStream(zip.outputStream()).use { output ->
            manifest.getJSONObject("files").keys().asSequence().forEach { path ->
                output.putNextEntry(ZipEntry(path))
                output.write(if (path == "cards.json") bytes else bundle.read(path, PackValidator.MAX_FILE))
                output.closeEntry()
            }
            output.putNextEntry(ZipEntry("manifest.json"))
            output.write(manifest.toString().toByteArray())
            output.closeEntry()
        }
        store.install(zip, PackArchiveDescriptor(version, zip.length(), digest(zip.readBytes())))
    }

    private fun digest(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    @Test
    fun `a catalog binds its version cards translations and media to one immutable snapshot`(): Unit =
        runBlocking {
            install(2)
            val repository = InstalledContentRepository(store)
            val english = repository.catalog(AppLanguage.EN)
            val japanese = repository.catalog(AppLanguage.JA)
            english.version shouldBe "update-2"
            english.cards.map { it.card.id } shouldBe japanese.cards.map { it.card.id }
            japanese.cards.all { it.card.revision == 2 && it.content.language == AppLanguage.JA && !it.content.fellBack } shouldBe true
            japanese.cards.all { it.card.image.contains("/update-2/") && it.card.audio.contains("/update-2/") } shouldBe true
            File(
                URI(
                    english.cards
                        .first()
                        .card.image,
                ),
            ).isFile shouldBe true
        }

    @Test
    fun `an ongoing session can reload its earlier catalog and media after activation and protected cleanup`(): Unit =
        runBlocking {
            install(2)
            val repository = InstalledContentRepository(store)
            val old = repository.catalog(AppLanguage.EN)
            install(3)
            store.recover(setOf(old.version))
            repository.catalog(AppLanguage.EN).version shouldBe "update-3"
            val pinned = repository.catalog(AppLanguage.JA, old.version)
            pinned.version shouldBe "update-2"
            pinned.cards.all { it.card.revision == 2 && it.content.translation.meaning == "日本語 update-2" } shouldBe true
            File(
                URI(
                    old.cards
                        .first()
                        .card.audio,
                ),
            ).isFile shouldBe true
        }

    @Test
    fun `withdrawn cards are excluded from the latest catalog while old session snapshots remain unchanged`(): Unit =
        runBlocking {
            install(2)
            val repository = InstalledContentRepository(store)
            val previous = repository.catalog(AppLanguage.EN)
            install(3, withdraw = "restroom")
            repository.catalog(AppLanguage.EN).cards.any { it.card.id.value == "restroom" } shouldBe false
            previous.cards.any { it.card.id.value == "restroom" } shouldBe true
            repository.catalog(AppLanguage.EN, "update-2").cards.any { it.card.id.value == "restroom" } shouldBe true
        }
}
