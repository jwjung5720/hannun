package app.hannun.feature.gallery

import app.hannun.core.domain.CurrentTime
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.port.SignTranslator
import app.hannun.core.domain.usecase.SignGallery
import app.hannun.core.domain.usecase.TranslateSignText
import app.hannun.core.domain.usecase.TranslationError
import app.hannun.core.testing.FakeClock
import app.hannun.core.testing.FakeDiscoveryPhotos
import app.hannun.core.testing.FakeGalleryPhotos
import app.hannun.core.testing.InMemoryGalleryStore
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.jupiter.api.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class GalleryTranslationTest {
    private val source = FakeDiscoveryPhotos()
    private val gallery = SignGallery(InMemoryGalleryStore(), FakeGalleryPhotos(source), source, CurrentTime(FakeClock()))

    @Test fun `translation runs only on request and does not alter saved OCR`(): Unit =
        runTest {
            val photo = gallery.capture("camera").valueOrNull()!!.photo
            gallery.saveText(photo, listOf("오독"))
            var calls = 0
            val model =
                GalleryViewModel(
                    gallery,
                    this,
                    TranslateSignText(
                        SignTranslator { text, _, _ ->
                            calls++
                            "$text meaning"
                        },
                    ),
                )
            runCurrent()
            calls shouldBe 0
            model.accept(GalleryIntent.Translate(photo, "수정", AppLanguage.EN))
            runCurrent()
            model.state.value.translation.result!!
                .text shouldBe "수정 meaning"
            model.state.value.photos
                .single()
                .recognizedText shouldBe "오독"
        }

    @Test fun `late result cannot replace a newer text or language request`(): Unit =
        runTest {
            val photo = gallery.capture("camera").valueOrNull()!!.photo
            val gate = CompletableDeferred<Unit>()
            val model =
                GalleryViewModel(
                    gallery,
                    this,
                    TranslateSignText(
                        SignTranslator { text, _, _ ->
                            if (text == "old") withContext(NonCancellable) { gate.await() }
                            text
                        },
                    ),
                )
            runCurrent()
            model.accept(GalleryIntent.Translate(photo, "old", AppLanguage.EN))
            runCurrent()
            model.accept(GalleryIntent.Translate(photo, "new", AppLanguage.JA))
            runCurrent()
            gate.complete(Unit)
            runCurrent()
            model.state.value.translation.result!!
                .text shouldBe "new"
            model.state.value.translation.result!!
                .language shouldBe AppLanguage.JA
        }

    @Test fun `failure retries on demand and duplicate in flight requests do not repeat`(): Unit =
        runTest {
            val photo = gallery.capture("camera").valueOrNull()!!.photo
            var calls = 0
            val gate = CompletableDeferred<Unit>()
            val model =
                GalleryViewModel(
                    gallery,
                    this,
                    TranslateSignText(
                        SignTranslator { _, _, _ ->
                            calls++
                            gate.await()
                            if (calls == 1) error("network")
                            "Exit"
                        },
                    ),
                )
            runCurrent()
            val request = GalleryIntent.Translate(photo, "출구", AppLanguage.EN)
            model.accept(request)
            model.accept(request)
            runCurrent()
            calls shouldBe 1
            gate.complete(Unit)
            runCurrent()
            model.state.value.translation.error shouldBe TranslationError.UNAVAILABLE
            model.accept(request)
            runCurrent()
            model.state.value.translation.result!!
                .text shouldBe "Exit"
            model.state.value.translation.error shouldBe null
        }

    @Test fun `deleted photo cannot receive an in flight translation`(): Unit =
        runTest {
            val photo = gallery.capture("camera").valueOrNull()!!.photo
            val gate = CompletableDeferred<Unit>()
            val model =
                GalleryViewModel(
                    gallery,
                    this,
                    TranslateSignText(
                        SignTranslator { _, _, _ ->
                            withContext(NonCancellable) { gate.await() }
                            "old"
                        },
                    ),
                )
            runCurrent()
            model.accept(GalleryIntent.Translate(photo, "출구", AppLanguage.EN))
            runCurrent()
            model.accept(GalleryIntent.Delete(photo))
            runCurrent()
            gate.complete(Unit)
            runCurrent()
            model.state.value.translation.result shouldBe null
            model.state.value.photos.size shouldBe 0
        }
}
