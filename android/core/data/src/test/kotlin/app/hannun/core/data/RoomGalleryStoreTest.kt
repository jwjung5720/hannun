package app.hannun.core.data

import app.hannun.core.domain.CurrentTime
import app.hannun.core.domain.model.GalleryPhoto
import app.hannun.core.domain.usecase.SignGallery
import app.hannun.core.testing.FakeClock
import app.hannun.core.testing.FakeDiscoveryPhotos
import app.hannun.core.testing.FakeGalleryPhotos
import app.hannun.core.testing.GalleryStoreContract
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.Instant

@RunWith(ContractRunner::class)
@Config(sdk = [35])
class RoomGalleryStoreTest : GalleryStoreContract() {
    private val databases = mutableListOf<LearningDatabase>()

    private fun open() = LearningDatabase.open(RuntimeEnvironment.getApplication(), null).also(databases::add)

    override fun createStore() = RoomGalleryStore(open())

    @Test fun `a corrupt metadata row cannot cause its valid photo file to be cleaned up`(): Unit =
        runBlocking {
            val db = open()
            db.galleryDao().insert(GalleryPhotoEntity("keep.jpg", 0, "가".repeat(GalleryPhoto.MAX_TEXT + 1)))
            val source = FakeDiscoveryPhotos()
            val photos = FakeGalleryPhotos(source)
            photos.stored += "keep.jpg"
            val gallery = SignGallery(RoomGalleryStore(db), photos, source, CurrentTime(FakeClock()))
            gallery.list().valueOrNull() shouldBe emptyList()
            photos.stored shouldBe setOf("keep.jpg")
        }

    @Test fun `corrupt line data keeps the photo and its text but drops the selection`(): Unit =
        runBlocking {
            val db = open()
            db.galleryDao().insert(GalleryPhotoEntity("keep.jpg", 0, "출구", "{not json"))
            db.galleryDao().insert(
                GalleryPhotoEntity("box.jpg", 1, "출구", "{\"w\":10,\"h\":10,\"lines\":[{\"t\":\"출구\",\"s\":true,\"b\":[0.9,0,0.1,1]}]}"),
            )
            val store = RoomGalleryStore(db)
            store.find("keep.jpg") shouldBe GalleryPhoto("keep.jpg", Instant.EPOCH, "출구")
            store.find("box.jpg") shouldBe GalleryPhoto("box.jpg", Instant.ofEpochMilli(1), "출구")
        }

    @Test fun `progress reset preserves gallery photos and recognized text`(): Unit =
        runBlocking {
            val db = open()
            val store = RoomGalleryStore(db)
            val photo = GalleryPhoto("photo.jpg", Instant.EPOCH, "한국어")
            store.insert(photo)
            RoomLearningStore(db).resetProgress()
            store.all() shouldBe listOf(photo)
        }

    @Test fun `corrupt rows are skipped without deleting them`(): Unit =
        runBlocking {
            val db = open()
            db.openHelper.writableDatabase.execSQL(
                "INSERT INTO gallery_photo(photo, captured_at, recognized_text) VALUES ('../bad.jpg', 0, NULL)",
            )
            RoomGalleryStore(db).all() shouldBe emptyList()
            db.openHelper.writableDatabase.query("SELECT COUNT(*) FROM gallery_photo").use {
                it.moveToFirst()
                it.getInt(0) shouldBe 1
            }
        }

    @After fun close() {
        databases.forEach { it.close() }
    }
}
