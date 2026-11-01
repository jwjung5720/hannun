package app.hannun.core.domain.model

import java.time.Instant

/** An app-private sign photo. OCR is optional and is never a translation or a verified label. */
data class GalleryPhoto(
    val photo: String,
    val capturedAt: Instant,
    val recognizedText: String? = null,
) {
    init {
        require(photo.matches(Discovery.PHOTO_NAME))
        require(recognizedText == null || recognizedText.length <= MAX_TEXT)
    }

    companion object {
        const val MAX_TEXT = 8_000
    }
}
