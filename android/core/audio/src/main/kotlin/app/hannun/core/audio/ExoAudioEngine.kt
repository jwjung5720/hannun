package app.hannun.core.audio

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import app.hannun.core.domain.model.AudioClip
import app.hannun.core.domain.port.AudioPlayer
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/** The supplied Player is owned here and accessed only on its application looper. */
class ExoAudioEngine(
    private val player: Player,
    private val uri: (String) -> String,
) : AudioEngine {
    private var listener: Player.Listener? = null

    override fun play(
        clip: AudioClip,
        events: (AudioEngineEvent) -> Unit,
    ) {
        val next =
            object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    if (isPlaying) events(AudioEngineEvent.PLAYING)
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_ENDED) events(AudioEngineEvent.ENDED)
                }

                override fun onPlayerError(error: PlaybackException) {
                    events(AudioEngineEvent.ERROR)
                }

                override fun onPlaybackSuppressionReasonChanged(playbackSuppressionReason: Int) {
                    if (playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS) {
                        events(AudioEngineEvent.INTERRUPTED)
                    }
                }

                override fun onPlayWhenReadyChanged(
                    playWhenReady: Boolean,
                    reason: Int,
                ) {
                    if (!playWhenReady &&
                        reason in
                        setOf(
                            Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS,
                            Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY,
                        )
                    ) {
                        events(AudioEngineEvent.INTERRUPTED)
                    }
                }
            }
        listener?.let(player::removeListener)
        listener = next
        player.addListener(next)
        player.setMediaItem(MediaItem.fromUri(uri(clip.path)))
        player.prepare()
        player.play()
    }

    override fun stop() {
        listener?.let(player::removeListener)
        listener = null
        player.stop()
        player.clearMediaItems()
    }

    override fun close() {
        player.release()
    }
}

fun createSpeechAudioPlayer(
    context: Context,
    io: CoroutineDispatcher,
): AudioPlayer {
    val app = context.applicationContext
    val attributes =
        AudioAttributes
            .Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
            .build()
    val native =
        ExoPlayer
            .Builder(app)
            .setAudioAttributes(attributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
    return SingleAudioPlayer(ExoAudioEngine(native) { "asset:///content/base/$it" }) { path ->
        withContext<Unit>(io) {
            app.assets.open("content/base/$path").use { input ->
                // Speculative I/O only: never prepare a second player or read the full recording.
                input.read(ByteArray(4_096))
            }
        }
    }
}
