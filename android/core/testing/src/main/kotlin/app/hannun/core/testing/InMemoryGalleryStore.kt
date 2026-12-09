package app.hannun.core.testing

import app.hannun.core.domain.model.GalleryPhoto
import app.hannun.core.domain.port.GalleryPhotos
import app.hannun.core.domain.port.GalleryStore
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class InMemoryGalleryStore : GalleryStore {
    private val mutex = Mutex()
    private val rows = linkedMapOf<String, GalleryPhoto>()
    var failWrites = false
    var failReads = false
    var failAfterInsert = false
    var beforeRead: suspend () -> Unit = {}

    override suspend fun all(): List<GalleryPhoto> {
        beforeRead()
        return mutex.withLock {
            check(!failReads)
            rows.values.sortedWith(compareByDescending<GalleryPhoto> { it.capturedAt }.thenByDescending { it.photo })
        }
    }

    override suspend fun find(photo: String): GalleryPhoto? =
        mutex.withLock {
            check(!failReads)
            rows[photo]
        }

    override suspend fun insert(photo: GalleryPhoto) =
        mutex.withLock {
            check(!failWrites && photo.photo !in rows)
            rows[photo.photo] = photo
            check(!failAfterInsert) { "uncertain commit" }
        }

    override suspend fun updateText(
        photo: String,
        text: String,
    ) = mutex.withLock {
        check(!failWrites)
        rows[photo]?.let { rows[photo] = it.copy(recognizedText = text, reading = null) }
        Unit
    }

    override suspend fun updateReading(
        photo: String,
        text: String,
        reading: app.hannun.core.domain.model.SignTextReading,
    ) = mutex.withLock {
        check(!failWrites)
        rows[photo]?.let { rows[photo] = it.copy(recognizedText = text, reading = reading) }
        Unit
    }

    override suspend fun delete(photo: String) =
        mutex.withLock {
            check(!failWrites)
            rows.remove(photo)
            Unit
        }
}

class FakeGalleryPhotos(
    private val source: FakeDiscoveryPhotos,
) : GalleryPhotos {
    val stored = linkedSetOf<String>()
    var failCopy = false
    var failDelete = false

    override suspend fun retain(photo: String) {
        check(!failCopy && (photo in stored || photo in source.stored))
        stored += photo
    }

    override suspend fun names(): Set<String> = stored.toSet()

    override suspend fun delete(photo: String) {
        check(!failDelete)
        stored -= photo
    }
}
