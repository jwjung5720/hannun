package app.hannun.core.domain.model

enum class ContentUpdateFailure { UNAVAILABLE, NETWORK, INVALID_CONTENT, STORAGE, APP_UPDATE_REQUIRED }

sealed interface ContentUpdateState {
    data object Idle : ContentUpdateState

    data object Checking : ContentUpdateState

    data class Downloading(
        val percent: Int,
    ) : ContentUpdateState

    data object Preparing : ContentUpdateState

    data class Updated(
        val version: String,
    ) : ContentUpdateState

    data object Current : ContentUpdateState

    data class Failed(
        val reason: ContentUpdateFailure,
    ) : ContentUpdateState
}
