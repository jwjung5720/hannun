package app.hannun.core.data

import app.hannun.core.data.content.ContentUpdateService
import app.hannun.core.data.content.DirectoryPackSource
import app.hannun.core.data.content.InstalledPackStore
import app.hannun.core.data.content.PackValidator
import app.hannun.core.data.content.UpdateOffer
import app.hannun.core.data.content.UpdateTransport
import app.hannun.core.domain.model.ContentUpdateFailure
import app.hannun.core.domain.model.ContentUpdateState
import app.hannun.core.testing.SequentialIdGenerator
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(ContractRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ContentUpdateServiceTest {
    @get:Rule val temporary = TemporaryFolder()
    private val source get() = DirectoryPackSource(File(requireNotNull(System.getProperty("hannun.contentRoot"))))
    private val store by lazy {
        InstalledPackStore(File(temporary.root, "packs"), source, PackValidator(1), Dispatchers.IO, SequentialIdGenerator("update"))
    }
    private var offer = UpdateOffer("next", 1, 1, "https://content.example/pack.zip", 10, "0".repeat(64))
    private var fail = false
    private var downloads = 0
    private var payload = byteArrayOf(1, 2, 3)
    private val transport =
        object : UpdateTransport {
            override suspend fun latest(): UpdateOffer {
                if (fail) throw IOException("offline")
                return offer
            }

            override suspend fun download(
                offer: UpdateOffer,
                destination: File,
                progress: (Int) -> Unit,
            ) {
                downloads++
                destination.writeBytes(payload)
                progress(100)
            }
        }

    private fun updater(network: UpdateTransport? = transport) =
        ContentUpdateService(store, network, File(temporary.root, "downloads"), 1, Dispatchers.IO, SequentialIdGenerator("download"))

    @Test
    fun `a valid download is activated only after full validation and can be reopened`(): Unit =
        runBlocking {
            val manifest = JSONObject(source.read("manifest.json", PackValidator.MAX_MANIFEST).toString(Charsets.UTF_8))
            manifest.put("pack_version", offer.version)
            val archive = temporary.newFile()
            ZipOutputStream(archive.outputStream()).use { zip ->
                manifest.getJSONObject("files").keys().asSequence().forEach { path ->
                    zip.putNextEntry(ZipEntry(path))
                    zip.write(source.read(path, PackValidator.MAX_FILE))
                    zip.closeEntry()
                }
                zip.putNextEntry(ZipEntry("manifest.json"))
                zip.write(manifest.toString().toByteArray())
                zip.closeEntry()
            }
            payload = archive.readBytes()
            offer =
                offer.copy(
                    size = payload.size.toLong(),
                    sha256 =
                        MessageDigest.getInstance("SHA-256").digest(payload).joinToString("") {
                            "%02x".format(it)
                        },
                )
            val updater = updater()
            updater.check()
            updater.state.value shouldBe ContentUpdateState.Updated("next")
            val reopened =
                InstalledPackStore(File(temporary.root, "packs"), source, PackValidator(1), Dispatchers.IO, SequentialIdGenerator("reopen"))
            reopened.active().pack.version shouldBe "next"
            File(temporary.root, "downloads").listFiles().orEmpty().size shouldBe 0
            downloads shouldBe 1
        }

    @Test
    fun `an unconfigured deployment reports unavailable without changing the active pack`(): Unit =
        runBlocking {
            val before = store.active().pack.version
            val updater = updater(null)
            updater.check()
            updater.state.value shouldBe ContentUpdateState.Failed(ContentUpdateFailure.UNAVAILABLE)
            store.active().pack.version shouldBe before
            downloads shouldBe 0
        }

    @Test
    fun `an unchanged opaque version is current without downloading`(): Unit =
        runBlocking {
            offer = offer.copy(version = store.active().pack.version)
            val updater = updater()
            updater.check()
            updater.state.value shouldBe ContentUpdateState.Current
            downloads shouldBe 0
        }

    @Test
    fun `an incompatible minimum app version cannot download or replace the active pack`(): Unit =
        runBlocking {
            offer = offer.copy(minAppVersion = 2)
            val updater = updater()
            updater.check()
            updater.state.value shouldBe ContentUpdateState.Failed(ContentUpdateFailure.APP_UPDATE_REQUIRED)
            downloads shouldBe 0
        }

    @Test
    fun `a failed network request permits a later retry`(): Unit =
        runBlocking {
            val updater = updater()
            fail = true
            updater.check()
            updater.state.value shouldBe ContentUpdateState.Failed(ContentUpdateFailure.NETWORK)
            fail = false
            offer = offer.copy(version = store.active().pack.version)
            updater.check()
            updater.state.value shouldBe ContentUpdateState.Current
        }

    @Test
    fun `a corrupted download leaves the active version intact and removes its temporary file`(): Unit =
        runBlocking {
            val before = store.active().pack.version
            val updater = updater()
            updater.check()
            updater.state.value shouldBe ContentUpdateState.Failed(ContentUpdateFailure.INVALID_CONTENT)
            store.active().pack.version shouldBe before
            File(temporary.root, "downloads").listFiles().orEmpty().size shouldBe 0
        }
}
