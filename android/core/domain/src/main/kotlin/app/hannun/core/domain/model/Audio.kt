package app.hannun.core.domain.model

data class AudioClip(
    val cardId: CardId,
    val path: String,
)

enum class AudioStatus { IDLE, LOADING, PLAYING, ERROR }

data class AudioState(
    val status: AudioStatus = AudioStatus.IDLE,
    val cardId: CardId? = null,
)
