package app.hannun.core.domain.port

import app.hannun.core.domain.model.AudioClip
import app.hannun.core.domain.model.AudioState
import kotlinx.coroutines.flow.StateFlow

/** Playback operations are confined to the injected UI dispatcher. */
interface AudioPlayer : AutoCloseable {
    val state: StateFlow<AudioState>

    fun play(clip: AudioClip)

    fun stop()

    suspend fun prefetch(clip: AudioClip)
}
