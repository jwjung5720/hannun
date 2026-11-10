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

    @Test
    fun `line boxes and the sign selection round trip and plain text updates clear them`(): Unit =
        runBlocking {
            val store = createStore()
            store.insert(GalleryPhoto("a.jpg", Instant.EPOCH))
            val reading =
                app.hannun.core.domain.model.SignTextReading(
                    listOf(
                        app.hannun.core.domain.model.SignTextLine(
                            "버스정류장",
                            app.hannun.core.domain.model
                                .TextBox(0.125f, 0.25f, 0.875f, 0.5f),
                            true,
                            0.625f,
                        ),
                        app.hannun.core.domain.model
                            .SignTextLine("BUS \"STOP\" 2", null, false),
                    ),
                    1600,
                    1200,
                )
            val text = listOf("버스정류장", "BUS").joinToString("\n")
            store.updateReading("a.jpg", text, reading)
            store.find("a.jpg") shouldBe GalleryPhoto("a.jpg", Instant.EPOCH, text, reading)
            store.all().single().reading shouldBe reading
            store.updateText("a.jpg", "출구")
            store.find("a.jpg") shouldBe GalleryPhoto("a.jpg", Instant.EPOCH, "출구")
            store.delete("a.jpg")
            store.updateReading("a.jpg", "late", reading)
            store.all() shouldBe emptyList()
        }
}
