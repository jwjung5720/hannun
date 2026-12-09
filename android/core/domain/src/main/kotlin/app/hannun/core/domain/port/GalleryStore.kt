package app.hannun.core.domain.port

import app.hannun.core.domain.model.GalleryPhoto

interface GalleryStore {
    /** Newest first, ties broken by descending photo name. */
    suspend fun all(): List<GalleryPhoto>

    /** Includes file references in corrupt metadata rows, which must never trigger photo deletion. */
    suspend fun referencedPhotos(): Set<String> = all().map { it.photo }.toSet()

    suspend fun find(photo: String): GalleryPhoto?

    /** Reject duplicate photo names. */
    suspend fun insert(photo: GalleryPhoto)

    /** Updates an existing row only. Never resurrects a deleted photo. */
    suspend fun updateText(
        photo: String,
        text: String,
    )

    /** Stores the full OCR text with its lines and selection. Updates an existing row only. */
    suspend fun updateReading(
        photo: String,
        text: String,
        reading: app.hannun.core.domain.model.SignTextReading,
    )

    suspend fun delete(photo: String)
}

/** Independent archive copies of already sanitized passport JPEGs, outside Android backup. */
interface GalleryPhotos {
    /** Copies a passport photo once; an existing archive copy is never overwritten. */
    suspend fun retain(photo: String)

    suspend fun names(): Set<String>

    suspend fun delete(photo: String)
}
