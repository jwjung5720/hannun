package app.hannun.core.data.content

import android.content.res.AssetManager
import android.net.Uri
import java.io.File
import java.io.InputStream
import java.nio.file.Files

interface PackSource {
    fun mediaUri(path: String): String = path

    fun read(
        path: String,
        limit: Long,
    ): ByteArray
}

internal fun safePackPath(path: String): Boolean =
    path.isNotEmpty() &&
        !path.startsWith("/") &&
        path.none { it == '\\' || it == ':' || it.code < 32 } &&
        path.split('/').none { it.isEmpty() || it == "." || it == ".." }

private fun InputStream.readLimited(limit: Long): ByteArray {
    require(limit in 0..Int.MAX_VALUE.toLong())
    val output = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    var total = 0L
    while (true) {
        val count = read(buffer)
        if (count == -1) break
        total += count
        require(total <= limit) { "file exceeds limit" }
        output.write(buffer, 0, count)
    }
    return output.toByteArray()
}

class DirectoryPackSource(
    private val root: File,
) : PackSource {
    override fun mediaUri(path: String): String {
        require(safePackPath(path)) { "Unsafe media path" }
        val absolute = File(root, path).absolutePath.replace('\\', '/')
        return Uri
            .Builder()
            .scheme("file")
            .authority("")
            .path(if (absolute.startsWith('/')) absolute else "/$absolute")
            .build()
            .toString()
    }

    override fun read(
        path: String,
        limit: Long,
    ): ByteArray {
        require(safePackPath(path)) { "unsafe path" }
        var current = root.toPath()
        require(!Files.isSymbolicLink(current)) { "symbolic root" }
        path.split('/').forEach {
            current = current.resolve(it)
            require(!Files.isSymbolicLink(current)) { "symbolic entry" }
        }
        val file = current.toFile()
        require(file.canonicalFile.toPath().startsWith(root.canonicalFile.toPath())) { "path escapes root" }
        return file.inputStream().use { it.readLimited(limit) }
    }
}

class AssetPackSource(
    private val assets: AssetManager,
    private val prefix: String = "content/base",
) : PackSource {
    override fun mediaUri(path: String): String {
        require(safePackPath(path)) { "Unsafe media path" }
        return Uri
            .Builder()
            .scheme("file")
            .authority("")
            .path("/android_asset/$prefix/$path")
            .build()
            .toString()
    }

    override fun read(
        path: String,
        limit: Long,
    ): ByteArray {
        require(safePackPath(path)) { "unsafe path" }
        return assets.open("$prefix/$path").use { it.readLimited(limit) }
    }
}
