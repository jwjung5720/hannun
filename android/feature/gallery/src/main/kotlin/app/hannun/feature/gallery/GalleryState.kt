package app.hannun.feature.gallery

import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.GalleryPhoto
import app.hannun.core.domain.model.SignTranslation
import app.hannun.core.domain.usecase.GalleryError
import app.hannun.core.domain.usecase.TranslationError

data class GalleryState(
    val loading: Boolean = true,
    val busy: Boolean = false,
    val photos: List<GalleryPhoto> = emptyList(),
    val latestPhoto: String? = null,
    val canRead: Boolean = false,
    val error: GalleryError? = null,
    val canRetry: Boolean = false,
    val canTranslate: Boolean = false,
    val translation: GalleryTranslation = GalleryTranslation(),
)

data class GalleryTranslation(
    val request: GalleryIntent.Translate? = null,
    val busy: Boolean = false,
    val result: SignTranslation? = null,
    val error: TranslationError? = null,
)

sealed interface GalleryIntent {
    data class Translate(
        val photo: String,
        val text: String,
        val language: AppLanguage,
        val allowDownload: Boolean = false,
    ) : GalleryIntent

    data class AddPhoto(
        val source: String,
    ) : GalleryIntent

    data class Read(
        val photo: String,
    ) : GalleryIntent

    /** Adds a recognized line to the sign text or removes it. */
    data class SelectLine(
        val photo: String,
        val line: Int,
        val selected: Boolean,
    ) : GalleryIntent

    data class Delete(
        val photo: String,
    ) : GalleryIntent

    data object PhotoUnavailable : GalleryIntent

    data object Retry : GalleryIntent

    data object Refresh : GalleryIntent
}
