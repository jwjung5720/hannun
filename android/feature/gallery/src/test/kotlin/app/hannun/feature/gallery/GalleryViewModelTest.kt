package app.hannun.feature.gallery

import app.hannun.core.domain.CurrentTime
import app.hannun.core.domain.usecase.GalleryError
import app.hannun.core.domain.usecase.SignGallery
import app.hannun.core.testing.FakeClock
import app.hannun.core.testing.FakeDiscoveryPhotos
import app.hannun.core.testing.FakeGalleryPhotos
import app.hannun.core.testing.FakeSignTextReader
import app.hannun.core.testing.InMemoryGalleryStore
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class GalleryViewModelTest {
    private val store = InMemoryGalleryStore()
    private val source = FakeDiscoveryPhotos()
    private val photos = FakeGalleryPhotos(source)
    private val reader = FakeSignTextReader(listOf("모르는 간판"))
    private val gallery = SignGallery(store, photos, source, CurrentTime(FakeClock()), reader)

    private fun TestScope.model() = GalleryViewModel(gallery, this).also { runCurrent() }

    private fun TestScope.go(
        model: GalleryViewModel,
        intent: GalleryIntent,
    ) {
        model.accept(intent)
        runCurrent()
    }

    @Test fun `tapping a line box changes the sign text without blocking the screen and keeps it after reload`(): Unit =
        runTest {
            reader.reading =
                app.hannun.core.domain.model.SignTextReading(
                    listOf(
                        app.hannun.core.domain.model
                            .SignTextLine(
                                "출구",
                                app.hannun.core.domain.model
                                    .TextBox(0f, 0f, 0.5f, 0.3f),
                            ),
                        app.hannun.core.domain.model
                            .SignTextLine(
                                "EXIT",
                                app.hannun.core.domain.model
                                    .TextBox(0f, 0.5f, 0.5f, 0.8f),
                            ),
                    ),
                    100,
                    100,
                )
            val model = model()
            go(model, GalleryIntent.AddPhoto("camera"))
            val photo =
                model.state.value.photos
                    .single()
                    .photo
            go(model, GalleryIntent.Read(photo))
            model.state.value.photos
                .single()
                .signText shouldBe "출구"

            model.accept(GalleryIntent.SelectLine(photo, 1, true))
            model.state.value.busy shouldBe false
            runCurrent()
            model.state.value.photos
                .single()
                .signText shouldBe listOf("출구", "EXIT").joinToString("\n")
            go(model, GalleryIntent.SelectLine(photo, 0, false))
            go(model, GalleryIntent.Refresh)
            model.state.value.photos
                .single()
                .signText shouldBe "EXIT"

            go(model, GalleryIntent.SelectLine(photo, 7, true))
            model.state.value.error shouldBe GalleryError.MISSING
            model.state.value.photos
                .single()
                .signText shouldBe "EXIT"
        }

    @Test fun `camera result received during initial loading is saved after loading`(): Unit =
        runTest {
            val gate = CompletableDeferred<Unit>()
            store.beforeRead = { gate.await() }
            val model = model()
            model.accept(GalleryIntent.AddPhoto("camera-return"))
            gate.complete(Unit)
            runCurrent()
            model.state.value.photos.size shouldBe 1
        }

    @Test fun `new photo selection is published only after its gallery row is visible`(): Unit =
        runTest {
            val model = model()
            val gate = CompletableDeferred<Unit>()
            store.beforeRead = { gate.await() }
            model.accept(GalleryIntent.AddPhoto("camera"))
            runCurrent()
            val snapshot = model.state.value
            val missingSelection = snapshot.latestPhoto != null && snapshot.photos.none { it.photo == snapshot.latestPhoto }
            gate.complete(Unit)
            runCurrent()
            missingSelection shouldBe false
            model.state.value.latestPhoto shouldBe
                model.state.value.photos
                    .single()
                    .photo
        }

    @Test fun `gallery lists saved photos without any installed cards`(): Unit =
        runTest {
            val item = gallery.capture("camera").valueOrNull()!!
            val model = model()
            model.state.value.loading shouldBe false
            model.state.value.photos shouldBe listOf(item)
            model.state.value.canRead shouldBe true
        }

    @Test fun `rapid capture callbacks save once and open the new photo`(): Unit =
        runTest {
            val model = model()
            model.accept(GalleryIntent.AddPhoto("camera"))
            model.accept(GalleryIntent.AddPhoto("camera"))
            runCurrent()
            model.state.value.photos.size shouldBe 1
            model.state.value.latestPhoto shouldBe
                model.state.value.photos
                    .single()
                    .photo
        }

    @Test fun `failed reading preserves the image and retries the same photo`(): Unit =
        runTest {
            val photo = gallery.capture("camera").valueOrNull()!!.photo
            val model = model()
            reader.fail = true
            go(model, GalleryIntent.Read(photo))
            model.state.value.error shouldBe GalleryError.READING
            model.state.value.photos
                .single()
                .photo shouldBe photo
            reader.fail = false
            go(model, GalleryIntent.Retry)
            model.state.value.error shouldBe null
            model.state.value.photos
                .single()
                .recognizedText shouldBe "모르는 간판"
        }

    @Test fun `failed deletion keeps the photo and retry removes only that item`(): Unit =
        runTest {
            val photo = gallery.capture("camera").valueOrNull()!!.photo
            gallery.capture("second")
            val model = model()
            store.failWrites = true
            go(model, GalleryIntent.Delete(photo))
            model.state.value.photos.size shouldBe 2
            model.state.value.error shouldBe GalleryError.STORAGE
            store.failWrites = false
            go(model, GalleryIntent.Retry)
            model.state.value.photos.size shouldBe 1
            (photo in photos.stored) shouldBe false
        }

    @Test fun `load failures recover and clear the error`(): Unit =
        runTest {
            store.failReads = true
            val model = model()
            model.state.value.error shouldBe GalleryError.STORAGE
            store.failReads = false
            go(model, GalleryIntent.Retry)
            model.state.value.loading shouldBe false
            model.state.value.error shouldBe null
        }
}
