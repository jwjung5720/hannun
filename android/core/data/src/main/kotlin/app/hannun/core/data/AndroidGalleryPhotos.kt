package app.hannun.core.data

import android.content.Context
import app.hannun.core.domain.model.Discovery
import app.hannun.core.domain.port.GalleryPhotos
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File

/** Copies sanitized JPEG bytes; no second decode and no extra photo quality loss. */
class AndroidGalleryPhotos(
    private val context: Context,
    private val source: AndroidDiscoveryPhotos,
    private val io: CoroutineDispatcher,
) : GalleryPhotos {
    private val directory get() = File(context.filesDir, "sign-gallery")

    fun file(name: String): File? = name.takeIf { it.matches(Discovery.PHOTO_NAME) }?.let { File(directory, it) }?.takeIf { it.isFile }

    override suspend fun retain(photo: String): Unit =
        withContext(io) {
            require(photo.matches(Discovery.PHOTO_NAME))
            if (file(photo) != null) return@withContext
            val original = requireNotNull(source.file(photo)) { "Photo is missing" }
            check(directory.isDirectory || directory.mkdirs())
            val temporary = File(directory, "$photo.tmp")
            try {
                original.inputStream().use { input -> temporary.outputStream().use { input.copyTo(it) } }
                check(temporary.renameTo(File(directory, photo)))
            } finally {
                temporary.delete()
            }
        }

    override suspend fun names(): Set<String> =
        withContext(io) {
            directory
                .listFiles()
                ?.filter { it.isFile && it.name.matches(Discovery.PHOTO_NAME) }
                ?.map { it.name }
                ?.toSet() ?: emptySet()
        }

    override suspend fun delete(photo: String): Unit =
        withContext(io) {
            require(photo.matches(Discovery.PHOTO_NAME))
            val file = File(directory, photo)
            check(!file.exists() || file.delete())
        }
}
