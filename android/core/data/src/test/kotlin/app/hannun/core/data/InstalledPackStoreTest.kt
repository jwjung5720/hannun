package app.hannun.core.data

import app.hannun.core.data.content.DirectoryPackSource
import app.hannun.core.data.content.InstallStage
import app.hannun.core.data.content.InstalledPackStore
import app.hannun.core.data.content.PackArchiveDescriptor
import app.hannun.core.data.content.PackValidator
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
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(ContractRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class InstalledPackStoreTest {
    @Test
    fun `a reserved active version cannot replace the pointer with a directory`(): Unit =
        runBlocking {
            val installer = store()
            val zip = archive("active")
            org.junit.Assert.assertThrows(
                IllegalArgumentException::class.java,
            ) { runBlocking { installer.install(zip, descriptor(zip, "active")) } }
            installer.active().pack.version shouldBe "base-1"
            File(root, "active").exists() shouldBe false
        }

    @Test
    fun `recovery validates the active pointer before deleting any older pack`(): Unit =
        runBlocking {
            val store = store()
            val previous = archive("pack-2")
            store.install(previous, descriptor(previous, "pack-2"))
            val latest = archive("pack-3")
            store.install(latest, descriptor(latest, "pack-3"))
            File(root, "active").writeText("missing-pack\n")
            org.junit.Assert.assertThrows(IllegalArgumentException::class.java) { runBlocking { store().recover(emptySet()) } }
            File(root, "pack-2/manifest.json").isFile shouldBe true
            File(root, "pack-3/manifest.json").isFile shouldBe true
        }

    @get:Rule val temporary = TemporaryFolder()
    private val bundle get() = DirectoryPackSource(File(requireNotNull(System.getProperty("hannun.contentRoot"))))
    private val root get() = File(temporary.root, "packs")

    private fun store(
        space: Long = Long.MAX_VALUE,
        fault: (InstallStage) -> Unit = {},
    ) = InstalledPackStore(
        root,
        bundle,
        PackValidator(1),
        Dispatchers.IO,
        SequentialIdGenerator("install"),
        spaceAvailable = { space },
        onStage = fault,
    )

    private fun files(version: String): MutableMap<String, ByteArray> {
        val manifest = JSONObject(bundle.read("manifest.json", PackValidator.MAX_MANIFEST).toString(Charsets.UTF_8))
        val files =
            manifest
                .getJSONObject(
                    "files",
                ).keys()
                .asSequence()
                .associateWith { bundle.read(it, PackValidator.MAX_FILE) }
                .toMutableMap()
        manifest.put("pack_version", version)
        files["manifest.json"] = manifest.toString().toByteArray()
        return files
    }

    private fun archive(
        version: String,
        change: (MutableMap<String, ByteArray>) -> Unit = {},
    ): File {
        val entries = files(version).also(change)
        val file = temporary.newFile()
        ZipOutputStream(file.outputStream()).use { zip ->
            entries.forEach { (path, bytes) ->
                zip.putNextEntry(ZipEntry(path))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return file
    }

    private fun descriptor(
        file: File,
        version: String,
    ) = PackArchiveDescriptor(
        version,
        file.length(),
        MessageDigest.getInstance("SHA-256").digest(file.readBytes()).joinToString("") { "%02x".format(it) },
    )

    @Test
    fun `CNT-16 activation and reopening expose only a completely validated pack`(): Unit =
        runBlocking {
            val store = store()
            store.active().pack.version shouldBe "base-1"
            val zip = archive("pack-2")
            store.install(zip, descriptor(zip, "pack-2"))
            store.active().pack.version shouldBe "pack-2"
            store().active().pack.version shouldBe "pack-2"
            store
                .version("base-1")
                .pack.cards.size shouldBe 10
            store()
                .version("pack-2")
                .source
                .read("cards.json", PackValidator.MAX_FILE)
                .size shouldBe
                files("pack-2").getValue("cards.json").size
        }

    @Test
    fun `CNT-17 a corrupt payload never replaces the previously activated pack`(): Unit =
        runBlocking {
            val store = store()
            val first = archive("pack-2")
            store.install(first, descriptor(first, "pack-2"))
            val broken = archive("pack-3") { it["audio/restroom.ogg"] = "broken".toByteArray() }
            runCatching { store.install(broken, descriptor(broken, "pack-3")) }.isFailure shouldBe true
            store().active().pack.version shouldBe "pack-2"
            File(root, "pack-3").exists() shouldBe false
        }

    @Test
    fun `CNT-15 interruption before the pointer swap retains the old pack and recovery removes orphans`(): Unit =
        runBlocking {
            val first = archive("pack-2")
            store().install(first, descriptor(first, "pack-2"))
            val interrupted = store { if (it == InstallStage.BEFORE_ACTIVATION) error("interrupted installation") }
            val next = archive("pack-3")
            runCatching { interrupted.install(next, descriptor(next, "pack-3")) }.isFailure shouldBe true
            val orphan = File(root, "_tmp-abandoned").apply { mkdirs() }
            File(orphan, "partial").writeText("incomplete")
            val reopened = store()
            reopened.recover(setOf("pack-2"))
            reopened.active().pack.version shouldBe "pack-2"
            orphan.exists() shouldBe false
        }

    @Test
    fun `CNT-20 recovery preserves an open session pack while removing unreferenced old packs`(): Unit =
        runBlocking {
            val store = store()
            listOf("pack-1", "pack-2", "pack-3").forEach { version ->
                val zip = archive(version)
                store.install(zip, descriptor(zip, version))
            }
            store().recover(setOf("pack-2"))
            File(root, "pack-1").exists() shouldBe false
            File(root, "pack-2").isDirectory shouldBe true
            store().version("pack-2").pack.version shouldBe "pack-2"
            store().active().pack.version shouldBe "pack-3"
        }

    @Test
    fun `CNT-21 insufficient storage leaves the active pointer and content unchanged`(): Unit =
        runBlocking {
            val first = archive("pack-2")
            store().install(first, descriptor(first, "pack-2"))
            val next = archive("pack-3")
            runCatching { store(space = 0).install(next, descriptor(next, "pack-3")) }.isFailure shouldBe true
            store().active().pack.version shouldBe "pack-2"
            File(root, "pack-3").exists() shouldBe false
        }

    @Test
    fun `CNT-17 archive checksum and byte length are verified before activation`(): Unit =
        runBlocking {
            val zip = archive("pack-2")
            val good = descriptor(zip, "pack-2")
            runCatching { store().install(zip, good.copy(sha256 = "0".repeat(64))) }.isFailure shouldBe true
            runCatching { store().install(zip, good.copy(size = good.size + 1)) }.isFailure shouldBe true
            store().active().pack.version shouldBe "base-1"
        }

    @Test
    fun `CNT-17 unsafe entry paths cannot write outside staging`(): Unit =
        runBlocking {
            val sentinel = File(temporary.root, "escape").apply { writeText("untouched") }
            listOf("../escape", "/escape", "C:/escape", "images\\escape").forEach { path ->
                val zip = archive("pack-2") { it[path] = "attack".toByteArray() }
                runCatching { store().install(zip, descriptor(zip, "pack-2")) }.isFailure shouldBe true
            }
            sentinel.readText() shouldBe "untouched"
            store().active().pack.version shouldBe "base-1"
        }

    @Test
    fun `CNT-17 symbolic attributes are rejected even when payloads pass manifest validation`(): Unit =
        runBlocking {
            val zip = archive("pack-2")
            val bytes = zip.readBytes()
            val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            var position = 0
            var changed = false
            while (position + 46 <= bytes.size) {
                if (buffer.getInt(position) == 0x02014b50) {
                    val length = buffer.getShort(position + 28).toInt() and 0xffff
                    if (position + 46 + length <= bytes.size && String(bytes, position + 46, length, Charsets.UTF_8) == "cards.json") {
                        buffer.putShort(position + 4, 0x0314.toShort())
                        buffer.putInt(position + 38, 0xa1ff shl 16)
                        changed = true
                        break
                    }
                }
                position++
            }
            changed shouldBe true
            zip.writeBytes(bytes)
            runCatching { store().install(zip, descriptor(zip, "pack-2")) }.isFailure shouldBe true
            store().active().pack.version shouldBe "base-1"
        }

    @Test
    fun `CNT-17 duplicate entry names are rejected even when both payloads match the manifest`(): Unit =
        runBlocking {
            val zip = archive("pack-2") { it["cards.jsoN"] = it.getValue("cards.json") }
            val bytes = zip.readBytes()
            val original = "cards.jsoN".toByteArray()
            val duplicate = "cards.json".toByteArray()
            for (position in 0..bytes.size - original.size) {
                if (original.indices.all { bytes[position + it] == original[it] }) duplicate.copyInto(bytes, position)
            }
            zip.writeBytes(bytes)
            runCatching { store().install(zip, descriptor(zip, "pack-2")) }.isFailure shouldBe true
            store().active().pack.version shouldBe "base-1"
        }

    @Test
    fun `CNT-17 a pack version cannot escape the managed root or mutate an installed version`(): Unit =
        runBlocking {
            val unsafe = archive("..")
            runCatching { store().install(unsafe, descriptor(unsafe, "..")) }.isFailure shouldBe true
            val first = archive("pack-2")
            store().install(first, descriptor(first, "pack-2"))
            val changed =
                archive("pack-2") {
                    val manifest = JSONObject(it.getValue("manifest.json").toString(Charsets.UTF_8))
                    manifest.getJSONArray("withdrawn").put("restroom")
                    it["manifest.json"] = manifest.toString().toByteArray()
                }
            runCatching { store().install(changed, descriptor(changed, "pack-2")) }.isFailure shouldBe true
            store().active().pack.withdrawn shouldBe emptySet()
        }
}
