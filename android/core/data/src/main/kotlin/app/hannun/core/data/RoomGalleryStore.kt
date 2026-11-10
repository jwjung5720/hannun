package app.hannun.core.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import app.hannun.core.domain.model.GalleryPhoto
import app.hannun.core.domain.model.SignTextLine
import app.hannun.core.domain.model.SignTextReading
import app.hannun.core.domain.model.TextBox
import app.hannun.core.domain.port.GalleryStore
import app.hannun.core.domain.port.Logger
import app.hannun.core.domain.port.NoopLogger
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.time.Instant

@Entity(tableName = "gallery_photo")
data class GalleryPhotoEntity(
    @PrimaryKey @ColumnInfo(name = "photo") val photo: String,
    @ColumnInfo(name = "captured_at") val capturedAt: Long,
    @ColumnInfo(name = "recognized_text") val recognizedText: String?,
    /** JSON lines with boxes and the sign selection (v8); null for text read before v8 or saved as plain text. */
    @ColumnInfo(name = "text_lines") val textLines: String? = null,
)

@Dao
interface GalleryDao {
    @Query("SELECT * FROM gallery_photo ORDER BY captured_at DESC, photo DESC")
    suspend fun all(): List<GalleryPhotoEntity>

    @Query("SELECT photo FROM gallery_photo")
    suspend fun referencedPhotos(): List<String>

    @Query("SELECT * FROM gallery_photo WHERE photo = :photo")
    suspend fun find(photo: String): GalleryPhotoEntity?

    @Insert suspend fun insert(row: GalleryPhotoEntity)

    @Query("UPDATE gallery_photo SET recognized_text = :text, text_lines = NULL WHERE photo = :photo")
    suspend fun updateText(
        photo: String,
        text: String,
    )

    @Query("UPDATE gallery_photo SET recognized_text = :text, text_lines = :lines WHERE photo = :photo")
    suspend fun updateReading(
        photo: String,
        text: String,
        lines: String,
    )

    @Query("DELETE FROM gallery_photo WHERE photo = :photo")
    suspend fun delete(photo: String)
}

class RoomGalleryStore(
    private val database: LearningDatabase,
    private val logger: Logger = NoopLogger,
) : GalleryStore {
    override suspend fun referencedPhotos(): Set<String> = database.galleryDao().referencedPhotos().toSet()

    override suspend fun all(): List<GalleryPhoto> = database.galleryDao().all().mapNotNull(::decode)

    override suspend fun find(photo: String): GalleryPhoto? = database.galleryDao().find(photo)?.let(::decode)

    override suspend fun insert(photo: GalleryPhoto) =
        database.writeMutex.withLock {
            database.galleryDao().insert(
                GalleryPhotoEntity(photo.photo, photo.capturedAt.toEpochMilli(), photo.recognizedText, photo.reading?.let(::encodeLines)),
            )
        }

    override suspend fun updateText(
        photo: String,
        text: String,
    ) = database.writeMutex.withLock {
        database.galleryDao().updateText(photo, text)
    }

    override suspend fun updateReading(
        photo: String,
        text: String,
        reading: SignTextReading,
    ) = database.writeMutex.withLock {
        database.galleryDao().updateReading(photo, text, encodeLines(reading))
    }

    override suspend fun delete(photo: String) = database.writeMutex.withLock { database.galleryDao().delete(photo) }

    private fun decode(row: GalleryPhotoEntity): GalleryPhoto? =
        try {
            GalleryPhoto(row.photo, Instant.ofEpochMilli(row.capturedAt), row.recognizedText, row.textLines?.let(::decodeLines))
        } catch (_: IllegalArgumentException) {
            logger.warn("GalleryStore") { "Skipped invalid gallery row" }
            null
        }

    /** A damaged selection only loses the boxes; the photo and its OCR text stay visible. */
    private fun decodeLines(json: String): SignTextReading? =
        try {
            val root = JSONObject(json)
            val lines = root.getJSONArray("lines")
            SignTextReading(
                (0 until lines.length()).map { index ->
                    val line = lines.getJSONObject(index)
                    val box =
                        line.optJSONArray("b")?.let { b ->
                            TextBox(b.getDouble(0).toFloat(), b.getDouble(1).toFloat(), b.getDouble(2).toFloat(), b.getDouble(3).toFloat())
                        }
                    val confidence = if (line.has("c")) line.getDouble("c").toFloat() else null
                    SignTextLine(line.getString("t"), box, line.getBoolean("s"), confidence)
                },
                root.getInt("w"),
                root.getInt("h"),
            )
        } catch (_: JSONException) {
            logger.warn("GalleryStore") { "Dropped unreadable text lines" }
            null
        } catch (_: IllegalArgumentException) {
            logger.warn("GalleryStore") { "Dropped invalid text lines" }
            null
        }

    private fun encodeLines(reading: SignTextReading): String =
        JSONObject()
            .put("w", reading.width)
            .put("h", reading.height)
            .put(
                "lines",
                JSONArray().apply {
                    reading.lines.forEach { line ->
                        val item = JSONObject().put("t", line.text).put("s", line.selected)
                        line.confidence?.let { item.put("c", it.toDouble()) }
                        line.box?.let { b ->
                            item.put(
                                "b",
                                JSONArray()
                                    .put(b.left.toDouble())
                                    .put(b.top.toDouble())
                                    .put(b.right.toDouble())
                                    .put(b.bottom.toDouble()),
                            )
                        }
                        put(item)
                    }
                },
            ).toString()
}
