package app.hannun.core.audio

import app.hannun.core.domain.model.AudioClip
import app.hannun.core.domain.model.AudioState
import app.hannun.core.domain.model.AudioStatus
import app.hannun.core.domain.port.AudioPlayer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class AudioEngineEvent { PLAYING, ENDED, ERROR, INTERRUPTED }

/** External media boundary; implementations own exactly one native player. */
interface AudioEngine : AutoCloseable {
    fun play(
        clip: AudioClip,
        events: (AudioEngineEvent) -> Unit,
    )

    fun stop()
}

class SingleAudioPlayer(
    private val engine: AudioEngine,
    private val readHeader: suspend (String) -> Unit,
) : AudioPlayer {
    private val mutableState = MutableStateFlow(AudioState())
    override val state: StateFlow<AudioState> = mutableState
    private var generation = 0L
    private var closed = false

    override fun play(clip: AudioClip) {
        if (closed) return
        val token = ++generation
        engine.stop()
        mutableState.value = AudioState(AudioStatus.LOADING, clip.cardId)
        try {
            engine.play(clip) { event ->
                if (token == generation && !closed) {
                    when (event) {
                        AudioEngineEvent.PLAYING -> mutableState.value = AudioState(AudioStatus.PLAYING, clip.cardId)
                        AudioEngineEvent.ENDED, AudioEngineEvent.INTERRUPTED -> stop()
                        AudioEngineEvent.ERROR -> fail(clip)
                    }
                }
            }
        } catch (_: Exception) {
            if (token == generation) fail(clip)
        }
    }

    private fun fail(clip: AudioClip) {
        generation++
        engine.stop()
        mutableState.value = AudioState(AudioStatus.ERROR, clip.cardId)
    }

    override fun stop() {
        if (closed) return
        generation++
        engine.stop()
        mutableState.value = AudioState()
    }

    override suspend fun prefetch(clip: AudioClip) {
        if (closed) return
        try {
            readHeader(clip.path)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // A speculative header read must never interrupt the currently playing clip.
        }
    }

    override fun close() {
        if (closed) return
        stop()
        closed = true
        engine.close()
    }
}
