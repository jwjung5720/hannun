package app.hannun.core.audio

import androidx.media3.common.Player
import app.hannun.core.domain.model.AudioClip
import app.hannun.core.domain.model.CardId
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.lang.reflect.Proxy

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExoAudioEngineTest {
    @Test
    fun `installed and bundled file URIs resolve to their original audio source`() {
        val installed = "file:///data/user/0/app.hannun/files/packs/v2/audio/a.ogg"
        speechAudioUri(installed) shouldBe installed
        speechAudioUri("file:///android_asset/content/base/audio/a.ogg") shouldBe "asset:///content/base/audio/a.ogg"
        speechAudioUri("audio/a.ogg") shouldBe "asset:///content/base/audio/a.ogg"
    }

    @Test
    fun `AUD-05 transient focus suppression stops the controller instead of resuming automatically`() {
        var listener: Player.Listener? = null
        val calls = mutableListOf<String>()
        val native =
            Proxy.newProxyInstance(Player::class.java.classLoader, arrayOf(Player::class.java)) { _, method, args ->
                calls += method.name
                if (method.name == "addListener") listener = args!![0] as Player.Listener
                when (method.returnType) {
                    java.lang.Boolean.TYPE -> false
                    java.lang.Integer.TYPE -> 0
                    java.lang.Long.TYPE -> 0L
                    java.lang.Float.TYPE -> 0f
                    else -> null
                }
            } as Player
        val events = mutableListOf<AudioEngineEvent>()
        val engine = ExoAudioEngine(native) { "asset:///$it" }
        engine.play(AudioClip(CardId("a"), "audio/a.ogg")) { events += it }
        calls.contains("prepare") shouldBe true
        calls.contains("play") shouldBe true
        listener!!.onPlaybackSuppressionReasonChanged(Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS)
        events shouldBe listOf(AudioEngineEvent.INTERRUPTED)
        events.clear()
        listener.onPlayWhenReadyChanged(false, Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY)
        events shouldBe listOf(AudioEngineEvent.INTERRUPTED)
        engine.stop()
        calls.takeLast(3) shouldBe listOf("removeListener", "stop", "clearMediaItems")
        engine.close()
        calls.last() shouldBe "release"
    }
}
