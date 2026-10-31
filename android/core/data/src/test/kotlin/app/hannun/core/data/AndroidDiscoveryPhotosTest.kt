package app.hannun.core.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import app.hannun.core.domain.model.Discovery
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
class AndroidDiscoveryPhotosTest {
    private val context = RuntimeEnvironment.getApplication()
    private var counter = 0
    private val photos = AndroidDiscoveryPhotos(context, Dispatchers.Unconfined, IdGenerator { "id-${++counter}/../x" })

    private fun source(
        width: Int,
        height: Int,
    ): String {
        val file = File(context.cacheDir, "source-$width-$height.png")
        file.outputStream().use { Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it) }
        return Uri.fromFile(file).toString()
    }

    @Test
    fun `imports re-encode a private safe-named JPEG and shrink large images`(): Unit =
        runBlocking {
            val name = photos.import(source(4000, 2000))
            name.matches(Discovery.PHOTO_NAME) shouldBe true
            val stored = photos.file(name)!!
            stored.parentFile!!.name shouldBe "discoveries"
            stored.readBytes().take(2) shouldBe listOf(0xFF.toByte(), 0xD8.toByte())
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(stored.path, bounds)
            maxOf(bounds.outWidth, bounds.outHeight) shouldBe 1600
            bounds.outWidth shouldBe 1600
            photos.names() shouldBe setOf(name)
        }

    @Test
    fun `small images keep their size`(): Unit =
        runBlocking {
            val stored = photos.file(photos.import(source(300, 200)))!!
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(stored.path, bounds)
            bounds.outWidth shouldBe 300
        }

    @Test
    fun `non images are rejected and leave no file`(): Unit =
        runBlocking {
            val text = File(context.cacheDir, "note.txt").apply { writeText("not an image") }
            runCatching { photos.import(Uri.fromFile(text).toString()) }.isFailure shouldBe true
            photos.names() shouldBe emptySet()
        }

    @Test
    fun `delete only touches safe names inside the private folder`(): Unit =
        runBlocking {
            val outside = File(context.filesDir, "keep.jpg").apply { writeText("x") }
            runCatching { photos.delete("../keep.jpg") }.isFailure shouldBe true
            outside.exists() shouldBe true
            val name = photos.import(source(10, 10))
            photos.delete(name)
            photos.names() shouldBe emptySet()
            photos.file(name) shouldBe null
            photos.delete(name)
        }
}
