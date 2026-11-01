package app.hannun.feature.gallery

import app.hannun.core.domain.model.GalleryPhoto
import app.hannun.core.domain.usecase.GalleryError

data class GalleryState(
    val loading: Boolean = true,
    val busy: Boolean = false,
    val photos: List<GalleryPhoto> = emptyList(),
    val latestPhoto: String? = null,
    val canRead: Boolean = false,
    val error: GalleryError? = null,
    val canRetry: Boolean = false,
)

sealed interface GalleryIntent {
    data class AddPhoto(
        val source: String,
    ) : GalleryIntent

    data class Read(
        val photo: String,
    ) : GalleryIntent

    data class Delete(
        val photo: String,
    ) : GalleryIntent

    data object PhotoUnavailable : GalleryIntent

    data object Retry : GalleryIntent

    data object Refresh : GalleryIntent
}
