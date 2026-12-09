package app.hannun.core.data

import app.hannun.core.data.content.DirectoryPackSource
import app.hannun.core.data.content.InstalledPackStore
import app.hannun.core.data.content.PackArchiveDescriptor
import app.hannun.core.data.content.PackValidator
import app.hannun.core.data.content.strictPackJson
import app.hannun.core.testing.SequentialIdGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipFile

@RunWith(ContractRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ExternalPackValidation {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun `candidate archive passes the production validator and atomic installer`(): Unit =
        runBlocking {
            val archive = File(requireNotNull(System.getProperty("hannun.packArchive")))
            require(archive.isFile && archive.length() in 1..(69L * 1024 * 1024))
            val manifest =
                ZipFile(archive).use { zip ->
                    val entry = requireNotNull(zip.getEntry("manifest.json"))
                    require(entry.size in 1..PackValidator.MAX_MANIFEST)
                    val bytes = zip.getInputStream(entry).use { it.readNBytes(PackValidator.MAX_MANIFEST.toInt() + 1) }
                    require(bytes.size <= PackValidator.MAX_MANIFEST)
                    strictPackJson(bytes, "manifest.json")
                }
            val checksum = MessageDigest.getInstance("SHA-256").digest(archive.readBytes()).joinToString("") { "%02x".format(it) }
            val store =
                InstalledPackStore(
                    File(temporary.root, "packs"),
                    DirectoryPackSource(File(requireNotNull(System.getProperty("hannun.contentRoot")))),
                    PackValidator(requireNotNull(System.getProperty("hannun.packAppVersion", "1")).toInt()),
                    Dispatchers.IO,
                    SequentialIdGenerator("external"),
                )
            val installed = store.install(archive, PackArchiveDescriptor(manifest.getString("pack_version"), archive.length(), checksum))
            check(store.active().pack.version == installed.pack.version)
        }
}
