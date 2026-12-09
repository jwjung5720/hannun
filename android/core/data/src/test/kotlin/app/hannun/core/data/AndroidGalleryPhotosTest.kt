package app.hannun.core.data

import android.graphics.Bitmap
import android.net.Uri
import app.hannun.core.domain.port.IdGenerator
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AndroidGalleryPhotosTest {
    private val context = RuntimeEnvironment.getApplication()
    private val source = AndroidDiscoveryPhotos(context, Dispatchers.Unconfined, IdGenerator { "photo" })
    private val gallery = AndroidGalleryPhotos(context, source, Dispatchers.Unconfined)

    @Test fun `an independent archive survives passport deletion without reencoding`(): Unit =
        runBlocking {
            val input = File(context.cacheDir, "input.png")
            input.outputStream().use { Bitmap.createBitmap(80, 60, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it) }
            val name = source.import(Uri.fromFile(input).toString())
            val bytes = source.file(name)!!.readBytes()
            gallery.retain(name)
            source.delete(name)
            gallery.retain(name)
            gallery.file(name)!!.readBytes().toList() shouldBe bytes.toList()
            gallery.names() shouldBe setOf(name)
            gallery.delete(name)
            gallery.names() shouldBe emptySet()
        }

    @Test fun `unsafe filenames cannot read or delete outside the archive`(): Unit =
        runBlocking {
            val outside = File(context.filesDir, "outside.jpg").apply { writeText("keep") }
            gallery.file("../outside.jpg") shouldBe null
            runCatching { gallery.retain("../outside.jpg") }.isFailure shouldBe true
            runCatching { gallery.delete("../outside.jpg") }.isFailure shouldBe true
            outside.readText() shouldBe "keep"
        }
}
