package app.hannun.app

import android.graphics.Bitmap
import com.google.mlkit.common.sdkinternal.MlKitContext
import com.google.mlkit.vision.common.InputImage
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MlKitSignTextReaderTest {
    @Test
    fun `first photo input initializes ML Kit lazily without the startup provider`() {
        val context = RuntimeEnvironment.getApplication()
        val photo = File(context.cacheDir, "ocr-input.jpg")
        val bitmap = Bitmap.createBitmap(64, 32, Bitmap.Config.ARGB_8888)
        photo.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) shouldBe true }
        bitmap.recycle()
        val reader = MlKitSignTextReader(context, { photo }, StandardTestDispatcher())

        runCatching { MlKitContext.getInstance() }.isFailure shouldBe true
        val image = reader.inputImage(photo.name)
        image.format shouldBe InputImage.IMAGE_FORMAT_BITMAP
        runCatching { MlKitContext.getInstance() }.isSuccess shouldBe true
        image.rotationDegrees shouldBe 0

        // Gallery and passport own independent readers in the same app process.
        val passportReader = MlKitSignTextReader(context, { photo }, StandardTestDispatcher())
        passportReader.inputImage(photo.name).format shouldBe InputImage.IMAGE_FORMAT_BITMAP
    }
}
