package app.hannun.app

import android.net.Uri
import coil3.request.ErrorResult
import coil3.request.ImageRequest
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
class GalleryImageLoadingTest {
    @Test fun `the app image loader displays an archived sign file`(): Unit =
        runBlocking {
            val context = RuntimeEnvironment.getApplication()
            val root = AppContainer(context)
            val input = File(context.cacheDir, "sign.webp")
            context.assets.open("content/base/images/exit.webp").use { source -> input.outputStream().use { source.copyTo(it) } }
            val photo = root.gallery.capture(Uri.fromFile(input).toString()).valueOrNull()!!
            val result = root.galleryImages.execute(ImageRequest.Builder(context).data(root.galleryPhotos.file(photo.photo)!!).build())
            if (result is ErrorResult) throw AssertionError("Archived JPEG could not be displayed", result.throwable)
            val thumbnail =
                root.galleryImages.execute(
                    ImageRequest
                        .Builder(context)
                        .data(root.galleryPhotos.file(photo.photo)!!)
                        .size(140, 140)
                        .build(),
                )
            if (thumbnail is ErrorResult) throw AssertionError("Archived thumbnail could not be displayed", thumbnail.throwable)
        }
}
