package app.hannun.core.domain.usecase

import app.hannun.core.domain.CurrentTime
import app.hannun.core.domain.model.GalleryPhoto
import app.hannun.core.testing.FakeDiscoveryPhotos
import app.hannun.core.testing.FakeGalleryPhotos
import app.hannun.core.testing.FakeSignTextReader
import app.hannun.core.testing.InMemoryGalleryStore
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class SignGalleryTest {
    private val store = InMemoryGalleryStore()
    private val source = FakeDiscoveryPhotos()
    private val photos = FakeGalleryPhotos(source)
    private val time = CurrentTime(Clock.fixed(Instant.parse("2026-11-01T09:00:00Z"), ZoneOffset.UTC))
    private val reader = FakeSignTextReader(listOf("출구 →", "모르는 간판"))
    private val gallery = SignGallery(store, photos, source, time, reader)

    @Test fun `reading keeps line boxes with the sign lines preselected and selection changes persist`(): Unit =
        runBlocking {
            val focusReader =
                FakeSignTextReader().apply {
                    reading =
                        app.hannun.core.domain.model.SignTextReading(
                            listOf(
                                app.hannun.core.domain.model.SignTextLine(
                                    "출구",
                                    app.hannun.core.domain.model
                                        .TextBox(0.1f, 0.1f, 0.6f, 0.3f),
                                ),
                                app.hannun.core.domain.model.SignTextLine(
                                    "EXIT",
                                    app.hannun.core.domain.model
                                        .TextBox(0.1f, 0.4f, 0.4f, 0.5f),
                                ),
                            ),
                            1000,
                            1000,
                        )
                }
            val focused = SignGallery(store, photos, source, time, focusReader)
            val name = focused.capture("camera").valueOrNull()!!.photo
            val read = focused.read(name).valueOrNull()!!
            read.recognizedText shouldBe "출구\nEXIT"
            read.signText shouldBe "출구"
            store.find(name)!!.reading shouldBe read.reading

            focused.select(name, 1, true).valueOrNull()!!.signText shouldBe "출구\nEXIT"
            store.find(name)!!.signText shouldBe "출구\nEXIT"
            focused.select(name, 9, true).errorOrNull() shouldBe GalleryError.MISSING
            focused.select("missing.jpg", 0, true).errorOrNull() shouldBe GalleryError.MISSING
        }

    @Test fun `selecting lines of a photo read before boxes existed is rejected without changes`(): Unit =
        runBlocking {
            val name = gallery.capture("camera").valueOrNull()!!.photo
            store.updateText(name, "출구")
            gallery.select(name, 0, false).errorOrNull() shouldBe GalleryError.MISSING
            store.find(name)!!.signText shouldBe "출구"
        }

    @Test fun `an archive committed before an exception is recovered without another capture`(): Unit =
        runBlocking {
            store.failAfterInsert = true
            val result = gallery.capture("camera")
            result.valueOrNull()!!.photo shouldBe store.all().single().photo
            store.all().size shouldBe 1
        }

    @Test
    fun `capture persists a photo without any card or OCR and survives source cleanup`(): Unit =
        runBlocking {
            val item = gallery.capture("content://camera/1").valueOrNull()!!
            item.recognizedText shouldBe null
            item.capturedAt shouldBe time.now()
            source.stored shouldBe emptySet()
            photos.stored shouldBe setOf(item.photo)
            gallery.list().valueOrNull() shouldBe listOf(item)
        }

    @Test
    fun `archiving is idempotent and cancelled passport imports remain in the gallery`(): Unit =
        runBlocking {
            val name = source.import("camera")
            val item = gallery.archive(name).valueOrNull()!!
            gallery.archive(name).valueOrNull() shouldBe item
            gallery.canDiscardSource(name) shouldBe true
            source.delete(name)
            gallery.list().valueOrNull() shouldBe listOf(item)
        }

    @Test
    fun `OCR text is retained even when no installed card matches and deletion cannot be undone by late OCR`(): Unit =
        runBlocking {
            val name = gallery.capture("camera").valueOrNull()!!.photo
            gallery.read(name).valueOrNull()!!.recognizedText shouldBe "출구 →\n모르는 간판"
            gallery.delete(name).valueOrNull() shouldBe Unit
            gallery.saveText(name, listOf("late"))
            gallery.list().valueOrNull() shouldBe emptyList()
            photos.stored shouldBe emptySet()
        }

    @Test
    fun `failed OCR preserves the photo and previous text for retry`(): Unit =
        runBlocking {
            val name = gallery.capture("camera").valueOrNull()!!.photo
            gallery.read(name)
            reader.fail = true
            gallery.read(name).errorOrNull() shouldBe GalleryError.READING
            gallery
                .list()
                .valueOrNull()!!
                .single()
                .recognizedText shouldBe "출구 →\n모르는 간판"
            photos.stored shouldBe setOf(name)
        }

    @Test
    fun `legacy rows are copied lazily and absent originals remain as missing-photo entries`(): Unit =
        runBlocking {
            source.stored += "legacy.jpg"
            store.insert(GalleryPhoto("legacy.jpg", time.now()))
            store.insert(GalleryPhoto("missing.jpg", time.now()))
            gallery.sourceReferences() shouldBe setOf("legacy.jpg", "missing.jpg")
            gallery.list().valueOrNull()!!.size shouldBe 2
            photos.stored shouldBe setOf("legacy.jpg")
            gallery.sourceReferences() shouldBe setOf("missing.jpg")
            gallery.canDiscardSource("legacy.jpg") shouldBe true
        }

    @Test
    fun `failed archive copying prevents source cleanup and failed deletion keeps the image`(): Unit =
        runBlocking {
            val name = source.import("camera")
            store.insert(GalleryPhoto(name, time.now()))
            photos.failCopy = true
            gallery.archive(name).errorOrNull() shouldBe GalleryError.PHOTO
            gallery.canDiscardSource(name) shouldBe false
            photos.failCopy = false
            gallery.archive(name)
            store.failWrites = true
            gallery.delete(name).errorOrNull() shouldBe GalleryError.STORAGE
            photos.stored shouldBe setOf(name)
        }

    @Test
    fun `gallery cleanup removes only unreferenced archive files and bounds recognized text`(): Unit =
        runBlocking {
            val item = gallery.capture("camera").valueOrNull()!!
            photos.stored += "orphan.jpg"
            gallery.saveText(item.photo, listOf("가".repeat(GalleryPhoto.MAX_TEXT + 10)))
            gallery
                .list()
                .valueOrNull()!!
                .single()
                .recognizedText!!
                .length shouldBe GalleryPhoto.MAX_TEXT
            photos.stored shouldBe setOf(item.photo)
            source.stored += "passport.jpg"
            gallery.delete(item.photo)
            source.stored shouldBe setOf("passport.jpg")
        }
}
