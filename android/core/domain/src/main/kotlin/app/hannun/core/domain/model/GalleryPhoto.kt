package app.hannun.core.domain.model

import java.time.Instant

/** An app-private sign photo. OCR is optional and is never a translation or a verified label. */
data class GalleryPhoto(
    val photo: String,
    val capturedAt: Instant,
    val recognizedText: String? = null,
    /** Lines with boxes and the learner's sign-text selection; null for photos read before v8. */
    val reading: SignTextReading? = null,
) {
    init {
        require(photo.matches(Discovery.PHOTO_NAME))
        require(recognizedText == null || recognizedText.length <= MAX_TEXT)
    }

    /** The selected sign lettering, or every recognized line when no selection exists. */
    val signText: String?
        get() =
            reading
                ?.takeIf { it.lines.isNotEmpty() }
                ?.lines
                ?.filter { it.selected }
                ?.joinToString("\n") { it.text }
                ?: recognizedText

    companion object {
        const val MAX_TEXT = 8_000
    }
}
