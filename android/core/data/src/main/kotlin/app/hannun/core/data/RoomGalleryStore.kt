package app.hannun.core.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import app.hannun.core.domain.model.GalleryPhoto
import app.hannun.core.domain.port.GalleryStore
import app.hannun.core.domain.port.Logger
import app.hannun.core.domain.port.NoopLogger
import kotlinx.coroutines.sync.withLock
import java.time.Instant

@Entity(tableName = "gallery_photo")
data class GalleryPhotoEntity(
    @PrimaryKey @ColumnInfo(name = "photo") val photo: String,
    @ColumnInfo(name = "captured_at") val capturedAt: Long,
    @ColumnInfo(name = "recognized_text") val recognizedText: String?,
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

    @Query("UPDATE gallery_photo SET recognized_text = :text WHERE photo = :photo")
    suspend fun updateText(
        photo: String,
        text: String,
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
            database.galleryDao().insert(GalleryPhotoEntity(photo.photo, photo.capturedAt.toEpochMilli(), photo.recognizedText))
        }

    override suspend fun updateText(
        photo: String,
        text: String,
    ) = database.writeMutex.withLock {
        database.galleryDao().updateText(photo, text)
    }

    override suspend fun delete(photo: String) = database.writeMutex.withLock { database.galleryDao().delete(photo) }

    private fun decode(row: GalleryPhotoEntity): GalleryPhoto? =
        try {
            GalleryPhoto(row.photo, Instant.ofEpochMilli(row.capturedAt), row.recognizedText)
        } catch (_: IllegalArgumentException) {
            logger.warn("GalleryStore") { "Skipped invalid gallery row" }
            null
        }
}
