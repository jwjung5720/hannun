package app.hannun.app

import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.TranslationModelRequired
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class MlKitSignTranslatorTest {
    private class RecordingBackend : TranslationBackend {
        var ready = false
        var downloads = 0
        var closed = false
        var fail = false
        var gate: CompletableDeferred<Unit>? = null

        override suspend fun isReady() = ready

        override suspend fun download() {
            downloads++
            gate?.await()
            ready = true
        }

        override suspend fun translate(text: String): String {
            check(ready)
            if (fail) error("translation failed")
            return "$text translated"
        }

        override fun close() {
            closed = true
        }
    }

    @Test fun `missing model is not downloaded before consent and client is closed`(): Unit =
        runTest {
            val backend = RecordingBackend()
            assertThrows<TranslationModelRequired> {
                MlKitSignTranslator { backend }.translate("영업시간", AppLanguage.EN, false)
            }
            backend.downloads shouldBe 0
            backend.closed shouldBe true
        }

    @Test fun `download completes before translating into requested language`(): Unit =
        runTest {
            val backend = RecordingBackend()
            val adapter =
                MlKitSignTranslator { language ->
                    language shouldBe AppLanguage.JA
                    backend
                }
            adapter.translate("영업시간", AppLanguage.JA, true) shouldBe "영업시간 translated"
            backend.downloads shouldBe 1
            backend.closed shouldBe true
        }

    @Test fun `installed model does not download again and failure releases client`(): Unit =
        runTest {
            val backend =
                RecordingBackend().apply {
                    ready = true
                    fail = true
                }
            assertThrows<IllegalStateException> {
                MlKitSignTranslator { backend }.translate("입구", AppLanguage.EN, true)
            }
            backend.downloads shouldBe 0
            backend.closed shouldBe true
        }

    @Test fun `cancelling a download wait releases the translator`(): Unit =
        runTest {
            val backend = RecordingBackend().apply { gate = CompletableDeferred() }
            val job = launch { MlKitSignTranslator { backend }.translate("입구", AppLanguage.EN, true) }
            runCurrent()
            job.cancel()
            runCurrent()
            backend.closed shouldBe true
        }
}
