package app.hannun.core.audio

import app.hannun.core.domain.model.AudioClip
import app.hannun.core.domain.model.AudioStatus
import app.hannun.core.domain.model.CardId
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class SingleAudioPlayerTest {
    private val first = AudioClip(CardId("a"), "audio/a.ogg")
    private val second = AudioClip(CardId("b"), "audio/b.ogg")
    private val engine = RecordingEngine()
    private val player = SingleAudioPlayer(engine) {}

    @Test
    fun `AUD-01 replacing playback stops the previous clip and ignores its late completion`() {
        player.play(first)
        val old = engine.events!!
        old(AudioEngineEvent.PLAYING)
        player.state.value.status shouldBe AudioStatus.PLAYING
        player.play(second)
        engine.requests shouldBe listOf("stop", "a", "stop", "b")
        old(AudioEngineEvent.ENDED)
        player.state.value.cardId shouldBe second.cardId
        player.state.value.status shouldBe AudioStatus.LOADING
        engine.events!!(AudioEngineEvent.PLAYING)
        player.state.value.status shouldBe AudioStatus.PLAYING
        engine.events!!(AudioEngineEvent.ENDED)
        player.state.value.status shouldBe AudioStatus.IDLE
    }

    @Test
    fun `AUD-02 and 03 explicit stop invalidates all pending events`() {
        player.play(first)
        val stale = engine.events!!
        player.stop()
        stale(AudioEngineEvent.PLAYING)
        stale(AudioEngineEvent.ERROR)
        player.state.value.status shouldBe AudioStatus.IDLE
        player.state.value.cardId shouldBe null
    }

    @Test
    fun `AUD-04 decoder failure remains retryable without any speech fallback`() {
        player.play(first)
        engine.events!!(AudioEngineEvent.ERROR)
        player.state.value.status shouldBe AudioStatus.ERROR
        player.state.value.cardId shouldBe first.cardId
        player.play(first)
        player.state.value.status shouldBe AudioStatus.LOADING
    }

    @Test
    fun `AUD-05 focus interruption stops playback and never resumes on stale ready events`() {
        player.play(first)
        val listener = engine.events!!
        listener(AudioEngineEvent.INTERRUPTED)
        listener(AudioEngineEvent.PLAYING)
        player.state.value.status shouldBe AudioStatus.IDLE
        engine.requests shouldBe listOf("stop", "a", "stop")
    }

    @Test
    fun `release is idempotent and no later input can start playback`() {
        player.play(first)
        val stale = engine.events!!
        player.close()
        player.close()
        player.play(second)
        stale(AudioEngineEvent.PLAYING)
        engine.releases shouldBe 1
        player.state.value.status shouldBe AudioStatus.IDLE
        engine.requests.count { it == "b" } shouldBe 0
    }

    @Test
    fun `prefetch reads only the requested header without changing current playback`(): Unit =
        runTest {
            val paths = mutableListOf<String>()
            val player = SingleAudioPlayer(engine) { paths += it }
            player.play(first)
            player.prefetch(second)
            paths shouldBe listOf("audio/b.ogg")
            player.state.value.cardId shouldBe first.cardId
            engine.requests shouldBe listOf("stop", "a")
        }

    private class RecordingEngine : AudioEngine {
        val requests = mutableListOf<String>()
        var events: ((AudioEngineEvent) -> Unit)? = null
        var releases = 0

        override fun play(
            clip: AudioClip,
            events: (AudioEngineEvent) -> Unit,
        ) {
            requests += clip.cardId.value
            this.events = events
        }

        override fun stop() {
            requests += "stop"
        }

        override fun close() {
            releases++
        }
    }
}
