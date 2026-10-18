package app.hannun.core.data.content

import app.hannun.core.domain.model.ContentPack
import app.hannun.core.domain.port.IdGenerator
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.BasicFileAttributes
import java.security.MessageDigest
import java.util.Locale

data class PackArchiveDescriptor(
    val version: String,
    val size: Long,
    val sha256: String,
)

data class OpenedContentPack(
    val pack: ContentPack,
    val source: PackSource,
)

enum class InstallStage { EXTRACTED, VALIDATED, BEFORE_ACTIVATION }

/** One process-wide instance, owned by AppContainer. Installed version directories are immutable. */
class InstalledPackStore(
    private val root: File,
    private val bundle: PackSource,
    private val validator: PackValidator,
    private val io: CoroutineDispatcher,
    private val ids: IdGenerator,
    private val spaceAvailable: (File) -> Long = { it.usableSpace },
    private val onStage: (InstallStage) -> Unit = {},
) {
    private val mutex = Mutex()
    private var base: OpenedContentPack? = null
    private val cache = HashMap<String, OpenedContentPack>()

    suspend fun active(): OpenedContentPack = withContext(io) { mutex.withLock { open(readPointer() ?: bundled().pack.version) } }

    suspend fun version(version: String): OpenedContentPack = withContext(io) { mutex.withLock { open(version) } }

    /** Missing directories after backup restore differ from a present but corrupt version. */
    suspend fun presentVersions(): Set<String> =
        withContext(io) {
            mutex.withLock {
                require(!Files.isSymbolicLink(root.toPath()))
                val children = if (root.exists()) requireNotNull(root.listFiles()) else emptyArray()
                children.filter { it.isDirectory && validVersion(it.name) }.mapTo(HashSet()) {
                    require(!Files.isSymbolicLink(it.toPath()))
                    it.name
                } + bundled().pack.version
            }
        }

    /** Call before exposing repositories/workers after cold start, never during live UI operations. */
    suspend fun recover(protectedVersions: Set<String>) =
        withContext(io) {
            mutex.withLock {
                ensureRoot()
                val active = open(readPointer() ?: bundled().pack.version).pack.version
                val retained = protectedVersions + setOf(active, bundled().pack.version)
                root.listFiles().orEmpty().forEach { child ->
                    if (child.name.startsWith("_tmp-") ||
                        child.name.startsWith("_active-") ||
                        child.isDirectory &&
                        child.name !in retained
                    ) {
                        removeManaged(child)
                        cache.remove(child.name)
                    }
                }
            }
        }

    suspend fun install(
        archive: File,
        expected: PackArchiveDescriptor,
    ): OpenedContentPack =
        withContext(io) {
            mutex.withLock {
                require(validVersion(expected.version) && expected.version != bundled().pack.version) { "Invalid or reserved pack version" }
                require(expected.size in 1..SafePackArchive.MAX_ARCHIVE && archive.length() == expected.size) { "Archive size mismatch" }
                require(
                    expected.sha256.matches(Regex("[0-9a-f]{64}")) && digest(archive) == expected.sha256,
                ) { "Archive checksum mismatch" }
                ensureRoot()
                val staging = File(root, "_tmp-${nextId()}")
                Files.createDirectory(staging.toPath())
                try {
                    SafePackArchive(spaceAvailable).extract(archive, staging)
                    onStage(InstallStage.EXTRACTED)
                    val previous = open(readPointer() ?: bundled().pack.version).pack.cards.associate { it.id.value to it.revision }
                    val source = DirectoryPackSource(staging)
                    val pack = validator.validate(source, previous)
                    require(pack.version == expected.version) { "Offered and installed versions differ" }
                    val manifest = strictPackJson(source.read("manifest.json", PackValidator.MAX_MANIFEST), "manifest.json")
                    val declared =
                        manifest
                            .getJSONObject("files")
                            .keys()
                            .asSequence()
                            .toSet() + "manifest.json"
                    val actual =
                        staging
                            .walkTopDown()
                            .filter { it.isFile }
                            .map { it.relativeTo(staging).invariantSeparatorsPath }
                            .toSet()
                    require(actual == declared) { "Undeclared archive payload" }
                    onStage(InstallStage.VALIDATED)
                    currentCoroutineContext().ensureActive()
                    val destination = File(root, expected.version)
                    if (destination.exists()) {
                        require(!Files.isSymbolicLink(destination.toPath())) { "Symbolic version directory" }
                        validator.validate(DirectoryPackSource(destination))
                        require(
                            source
                                .read(
                                    "manifest.json",
                                    PackValidator.MAX_MANIFEST,
                                ).contentEquals(DirectoryPackSource(destination).read("manifest.json", PackValidator.MAX_MANIFEST)),
                        ) {
                            "Installed versions are immutable"
                        }
                    } else {
                        Files.move(staging.toPath(), destination.toPath(), StandardCopyOption.ATOMIC_MOVE)
                    }
                    onStage(InstallStage.BEFORE_ACTIVATION)
                    currentCoroutineContext().ensureActive()
                    activate(expected.version)
                    OpenedContentPack(pack, DirectoryPackSource(destination)).also { cache[pack.version] = it }
                } finally {
                    if (staging.exists()) removeManaged(staging)
                }
            }
        }

    private fun bundled(): OpenedContentPack = base ?: OpenedContentPack(validator.validate(bundle), bundle).also { base = it }

    private fun open(version: String): OpenedContentPack {
        require(!Files.isSymbolicLink(root.toPath())) { "Symbolic pack root" }
        require(validVersion(version)) { "Unsafe pack version" }
        if (version == bundled().pack.version) return bundled()
        return cache.getOrPut(version) {
            val source = DirectoryPackSource(File(root, version))
            OpenedContentPack(validator.validate(source).also { require(it.version == version) }, source)
        }
    }

    private fun ensureRoot() {
        require(!Files.isSymbolicLink(root.toPath())) { "Symbolic pack root" }
        Files.createDirectories(root.toPath())
    }

    private fun readPointer(): String? {
        require(!Files.isSymbolicLink(root.toPath())) { "Symbolic pack root" }
        val pointer = File(root, "active")
        require(!Files.isSymbolicLink(pointer.toPath())) { "Symbolic pack pointer" }
        if (!pointer.exists()) return null
        require(pointer.isFile && pointer.length() in 1..256) { "Invalid pack pointer" }
        return pointer.readText(Charsets.UTF_8).trimEnd('\n', '\r').also { require(validVersion(it)) { "Unsafe active version" } }
    }

    private fun activate(version: String) {
        val next = File(root, "_active-${nextId()}")
        try {
            Files.createFile(next.toPath())
            FileOutputStream(next).use { output ->
                output.write((version + "\n").toByteArray())
                output.fd.sync()
            }
            Files.move(next.toPath(), File(root, "active").toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(next.toPath())
        }
    }

    private suspend fun digest(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(8192)
            while (true) {
                currentCoroutineContext().ensureActive()
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(Locale.ROOT, it) }
    }

    private fun nextId(): String = ids.newId().also { require(it.matches(Regex("[A-Za-z0-9_-]{1,80}"))) }

    private fun removeManaged(file: File) {
        val path = file.toPath().toAbsolutePath().normalize()
        val managed = root.toPath().toAbsolutePath().normalize()
        require(path != managed && path.startsWith(managed)) { "Cleanup escapes managed root" }
        if (Files.isSymbolicLink(path)) {
            Files.delete(path)
            return
        }
        require(file.canonicalFile.toPath().startsWith(root.canonicalFile.toPath())) { "Cleanup escapes canonical root" }
        Files.walkFileTree(
            path,
            object : SimpleFileVisitor<Path>() {
                override fun visitFile(
                    file: Path,
                    attributes: BasicFileAttributes,
                ): FileVisitResult {
                    Files.delete(file)
                    return FileVisitResult.CONTINUE
                }

                override fun postVisitDirectory(
                    directory: Path,
                    failure: java.io.IOException?,
                ): FileVisitResult {
                    if (failure != null) throw failure
                    Files.delete(directory)
                    return FileVisitResult.CONTINUE
                }
            },
        )
    }

    private fun validVersion(version: String): Boolean = version != "active" && version.matches(Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,79}"))
}
