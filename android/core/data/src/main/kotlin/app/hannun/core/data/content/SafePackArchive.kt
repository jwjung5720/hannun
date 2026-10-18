package app.hannun.core.data.content

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.util.Locale
import java.util.zip.ZipFile
import org.apache.commons.compress.archivers.zip.ZipFile as MetadataZipFile

class PackSpaceException : IOException("Not enough storage for content")

/** Commons reads Unix metadata; the platform decodes only STORED/DEFLATED payloads. */
internal class SafePackArchive(
    private val spaceAvailable: (File) -> Long,
) {
    suspend fun extract(
        archive: File,
        destination: File,
    ) {
        ZipFile(archive).use { zip ->
            require(zip.size() in 1..PackValidator.MAX_ENTRIES + 1) { "Archive entry count limit" }
            MetadataZipFile.builder().setFile(archive).get().use { metadata ->
                val entries = zip.entries().asSequence().toList()
                val attributes = metadata.entries.asSequence().toList()
                require(entries.size in 1..PackValidator.MAX_ENTRIES + 1) { "Archive entry count limit" }
                require(entries.map { it.name } == attributes.map { it.name }) { "Ambiguous archive names" }
                val names = HashSet<String>()
                var declaredTotal = 0L
                entries.zip(attributes).forEach { (entry, attributes) ->
                    val name = entry.name.removeSuffix("/")
                    require(safePackPath(name)) { "Unsafe archive path" }
                    require(names.add(name.lowercase(Locale.ROOT))) { "Duplicate archive path" }
                    val kind = ((attributes.externalAttributes ushr 16) and 0xf000).toInt()
                    require(
                        !attributes.isUnixSymlink && kind in setOf(0, if (entry.isDirectory) 0x4000 else 0x8000),
                    ) { "Non-regular archive entry" }
                    require(!attributes.generalPurposeBit.usesEncryption() && entry.method in setOf(0, 8)) { "Unsupported archive method" }
                    val limit = if (name == "manifest.json") PackValidator.MAX_MANIFEST else PackValidator.MAX_FILE
                    require(entry.size in 0..limit) { "Archive file size limit" }
                    declaredTotal += entry.size
                    require(declaredTotal <= PackValidator.MAX_TOTAL + PackValidator.MAX_MANIFEST) { "Archive total size limit" }
                }
                if (spaceAvailable(requireNotNull(destination.parentFile)) < declaredTotal + POINTER_RESERVE) throw PackSpaceException()
                var actualTotal = 0L
                entries.forEach { entry ->
                    currentCoroutineContext().ensureActive()
                    val target = File(destination, entry.name.removeSuffix("/"))
                    require(target.canonicalFile.toPath().startsWith(destination.canonicalFile.toPath())) { "Archive escapes staging" }
                    if (entry.isDirectory) {
                        Files.createDirectories(target.toPath())
                    } else {
                        Files.createDirectories(requireNotNull(target.parentFile).toPath())
                        Files.createFile(target.toPath())
                        zip.getInputStream(entry).use { input ->
                            target.outputStream().use { output ->
                                val buffer = ByteArray(8192)
                                var actual = 0L
                                while (true) {
                                    currentCoroutineContext().ensureActive()
                                    val count = input.read(buffer)
                                    if (count < 0) break
                                    actual += count
                                    actualTotal += count
                                    require(
                                        actual <= entry.size && actualTotal <= PackValidator.MAX_TOTAL + PackValidator.MAX_MANIFEST,
                                    ) { "Expanded archive exceeds limits" }
                                    output.write(buffer, 0, count)
                                }
                                require(actual == entry.size) { "Archive length mismatch" }
                            }
                        }
                    }
                }
            }
        }
    }

    companion object {
        const val MAX_ARCHIVE = PackValidator.MAX_TOTAL + PackValidator.MAX_MANIFEST + 4L * 1024 * 1024
        private const val POINTER_RESERVE = 128L * 1024
    }
}
