package app.hannun.core.data

import app.hannun.core.domain.model.GalleryPhoto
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
            db.openHelper.writableDatabase.execSQL("INSERT INTO gallery_photo VALUES ('../bad.jpg', 0, NULL)")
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
