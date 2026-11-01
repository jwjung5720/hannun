package app.hannun.core.testing

import app.hannun.core.domain.model.GalleryPhoto
import app.hannun.core.domain.port.GalleryStore
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import java.time.Instant

abstract class GalleryStoreContract {
    protected abstract fun createStore(): GalleryStore

    @Test
    fun `photos persist newest first and duplicate names are rejected`(): Unit =
        runBlocking {
            val store = createStore()
            val a = GalleryPhoto("a.jpg", Instant.ofEpochMilli(10))
            val b = GalleryPhoto("b.jpg", Instant.ofEpochMilli(20), "출구")
            store.insert(a)
            store.insert(b)
            store.all() shouldBe listOf(b, a)
            store.find("a.jpg") shouldBe a
            runCatching { store.insert(a) }.isFailure shouldBe true
        }

    @Test
    fun `recognized text updates only existing rows and deletion is idempotent`(): Unit =
        runBlocking {
            val store = createStore()
            val item = GalleryPhoto("a.jpg", Instant.EPOCH)
            store.insert(item)
            store.updateText("a.jpg", "출구")
            store.find("a.jpg") shouldBe item.copy(recognizedText = "출구")
            store.delete("a.jpg")
            store.delete("a.jpg")
            store.updateText("a.jpg", "late")
            store.all() shouldBe emptyList()
        }
}
