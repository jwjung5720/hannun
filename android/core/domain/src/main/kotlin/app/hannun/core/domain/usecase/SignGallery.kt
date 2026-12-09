package app.hannun.core.domain.usecase

import app.hannun.core.domain.CurrentTime
import app.hannun.core.domain.model.GalleryPhoto
import app.hannun.core.domain.port.DiscoveryPhotos
import app.hannun.core.domain.port.GalleryPhotos
import app.hannun.core.domain.port.GalleryStore
import app.hannun.core.domain.port.SignTextReader
import app.hannun.core.domain.result.DomainResult
import app.hannun.core.domain.rules.SignTextFocus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class GalleryError { STORAGE, PHOTO, READING, MISSING }

class SignGallery(
    private val store: GalleryStore,
    private val photos: GalleryPhotos,
    private val sourcePhotos: DiscoveryPhotos,
    private val time: CurrentTime,
    private val reader: SignTextReader? = null,
) {
    private val mutex = Mutex()
    val canRead: Boolean get() = reader != null

    suspend fun list(): DomainResult<List<GalleryPhoto>, GalleryError> =
        mutex.withLock {
            guardStorage(GalleryError.STORAGE) {
                val items = store.all()
                // v7 migrates legacy metadata once; copy the corresponding files on first access.
                items.forEach { bestEffort { photos.retain(it.photo) } }
                val referenced = store.referencedPhotos()
                bestEffort { (photos.names() - referenced).forEach { photos.delete(it) } }
                DomainResult.Ok(items)
            }
        }

    suspend fun archive(photo: String): DomainResult<GalleryPhoto, GalleryError> = mutex.withLock { archiveInternal(photo) }

    private suspend fun archiveInternal(photo: String): DomainResult<GalleryPhoto, GalleryError> {
        if (!photo.matches(app.hannun.core.domain.model.Discovery.PHOTO_NAME)) return DomainResult.Err(GalleryError.PHOTO)
        try {
            photos.retain(photo)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return DomainResult.Err(GalleryError.PHOTO)
        }
        return guardStorage(GalleryError.STORAGE) {
            val item =
                store.find(photo) ?: GalleryPhoto(photo, time.now()).let { pending ->
                    try {
                        store.insert(pending)
                        pending
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        store.find(photo) ?: throw failure
                    }
                }
            DomainResult.Ok(item)
        }
    }

    suspend fun capture(source: String): DomainResult<GalleryPhoto, GalleryError> =
        mutex.withLock {
            val photo =
                try {
                    sourcePhotos.import(source)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    return@withLock DomainResult.Err(GalleryError.PHOTO)
                }
            archiveInternal(photo).also { bestEffort { sourcePhotos.delete(photo) } }
        }

    suspend fun read(photo: String): DomainResult<GalleryPhoto, GalleryError> =
        mutex.withLock {
            guardStorage(GalleryError.STORAGE) {
                val existing = store.find(photo) ?: return@guardStorage DomainResult.Err(GalleryError.MISSING)
                val active = reader ?: return@guardStorage DomainResult.Err(GalleryError.READING)
                val raw =
                    try {
                        active.readSign(photo)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        return@guardStorage DomainResult.Err(GalleryError.READING)
                    }
                val reading = SignTextFocus.preselect(raw.copy(lines = raw.lines.filter { it.text.isNotBlank() }))
                val text = text(reading.lines.map { it.text })
                store.updateReading(photo, text, reading)
                DomainResult.Ok(existing.copy(recognizedText = text, reading = reading))
            }
        }

    /** Adds a recognized line to the sign text or removes it; photos read before line boxes existed have none. */
    suspend fun select(
        photo: String,
        line: Int,
        selected: Boolean,
    ): DomainResult<GalleryPhoto, GalleryError> =
        mutex.withLock {
            guardStorage(GalleryError.STORAGE) {
                val existing = store.find(photo) ?: return@guardStorage DomainResult.Err(GalleryError.MISSING)
                val reading = existing.reading
                if (reading == null || line !in reading.lines.indices) return@guardStorage DomainResult.Err(GalleryError.MISSING)
                val changed = SignTextFocus.toggle(reading, line, selected)
                store.updateReading(photo, existing.recognizedText.orEmpty(), changed)
                DomainResult.Ok(existing.copy(reading = changed))
            }
        }

    suspend fun saveText(
        photo: String,
        lines: List<String>,
    ): DomainResult<Unit, GalleryError> =
        mutex.withLock {
            guardStorage(GalleryError.STORAGE) {
                store.updateText(photo, text(lines))
                DomainResult.Ok(Unit)
            }
        }

    suspend fun delete(photo: String): DomainResult<Unit, GalleryError> =
        mutex.withLock {
            guardStorage(GalleryError.STORAGE) {
                store.delete(photo)
                bestEffort { photos.delete(photo) }
                DomainResult.Ok(Unit)
            }
        }

    /** Keep an uncopied legacy source until it has been archived successfully. */
    suspend fun canDiscardSource(photo: String): Boolean =
        mutex.withLock {
            try {
                if (photo !in store.referencedPhotos()) return@withLock true
                photos.retain(photo)
                true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                false
            }
        }

    suspend fun sourceReferences(): Set<String> =
        mutex.withLock {
            store.referencedPhotos() - photos.names()
        }

    private fun text(lines: List<String>): String = lines.joinToString("\n").trim().take(GalleryPhoto.MAX_TEXT)

    private suspend fun bestEffort(action: suspend () -> Unit) {
        try {
            action()
        } catch (
            cancelled: CancellationException,
        ) {
            throw cancelled
        } catch (_: Exception) {
            // Retry cleanup on the next list.
        }
    }
}
