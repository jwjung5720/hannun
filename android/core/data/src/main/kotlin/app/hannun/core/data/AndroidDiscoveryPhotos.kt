package app.hannun.core.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import app.hannun.core.domain.model.Discovery
import app.hannun.core.domain.port.DiscoveryPhotos
import app.hannun.core.domain.port.IdGenerator
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

/**
 * Stores passport photos in app-private files (excluded from backup). Every import is decoded and
 * re-encoded as JPEG, which drops EXIF metadata such as GPS location; orientation is applied first.
 */
class AndroidDiscoveryPhotos(
    private val context: Context,
    private val io: CoroutineDispatcher,
    private val ids: IdGenerator,
    private val maxEdge: Int = 1600,
) : DiscoveryPhotos {
    private val directory get() = File(context.filesDir, "discoveries")

    /** Null when the record's photo is missing, e.g. after a restore (photos are not backed up). */
    fun file(name: String): File? = name.takeIf { it.matches(Discovery.PHOTO_NAME) }?.let { File(directory, it) }?.takeIf { it.isFile }

    override suspend fun import(source: String): String =
        withContext(io) {
            val uri = Uri.parse(source)
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri).use {
                requireNotNull(it) { "Unreadable photo" }.let { s ->
                    BitmapFactory.decodeStream(s, null, bounds)
                }
            }
            require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Not an image" }
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxEdge) sample *= 2
            val decoded =
                resolver.openInputStream(uri).use { stream ->
                    BitmapFactory.decodeStream(requireNotNull(stream), null, BitmapFactory.Options().apply { inSampleSize = sample })
                } ?: error("Not an image")
            val rotation =
                runCatching {
                    resolver.openInputStream(uri).use { stream ->
                        when (ExifInterface(requireNotNull(stream)).getAttributeInt(ExifInterface.TAG_ORIENTATION, 0)) {
                            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                            else -> 0f
                        }
                    }
                }.getOrDefault(0f)
            val scale = minOf(1f, maxEdge.toFloat() / max(decoded.width, decoded.height))
            val matrix = Matrix().apply { if (scale < 1f) postScale(scale, scale) else Unit }.apply { postRotate(rotation) }
            val output =
                if (scale < 1f || rotation != 0f) {
                    Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
                } else {
                    decoded
                }
            val safeId =
                ids
                    .newId()
                    .filter { it.isLetterOrDigit() || it == '-' || it == '_' }
                    .take(48)
                    .ifEmpty { "photo" }
            val name = "$safeId.jpg"
            directory.mkdirs()
            val temporary = File(directory, "$safeId.tmp")
            try {
                temporary.outputStream().use { check(output.compress(Bitmap.CompressFormat.JPEG, 85, it)) { "Could not save photo" } }
                val target = File(directory, name)
                check(!target.exists() && temporary.renameTo(target)) { "Could not save photo" }
            } finally {
                temporary.delete()
            }
            check(name.matches(Discovery.PHOTO_NAME))
            name
        }

    override suspend fun delete(name: String) =
        withContext(io) {
            require(name.matches(Discovery.PHOTO_NAME)) { "Unsafe photo name" }
            File(directory, name).delete()
            Unit
        }

    override suspend fun names(): Set<String> =
        withContext(io) {
            directory
                .listFiles()
                ?.map { it.name }
                ?.filter { it.matches(Discovery.PHOTO_NAME) }
                ?.toSet() ?: emptySet()
        }
}
