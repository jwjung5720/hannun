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

    @Test
    fun `line boxes become fractions of the photo and are clamped to its edges`() {
        val reading =
            signTextReading(
                800,
                400,
                listOf(
                    OcrLine("버스정류장", android.graphics.Rect(100, 100, 700, 200), 0.75f),
                    OcrLine("edge", android.graphics.Rect(-20, 380, 900, 420), 1.5f),
                    OcrLine("nobox", null, Float.NaN),
                ),
            )
        reading.width shouldBe 800
        reading.height shouldBe 400
        reading.lines.map { it.text } shouldBe listOf("버스정류장", "edge", "nobox")
        reading.lines[0].box shouldBe
            app.hannun.core.domain.model
                .TextBox(0.125f, 0.25f, 0.875f, 0.5f)
        reading.lines[1].box shouldBe
            app.hannun.core.domain.model
                .TextBox(0f, 0.95f, 1f, 1f)
        reading.lines[2].box shouldBe null
        reading.lines.map { it.confidence } shouldBe listOf(0.75f, 1f, null)
        signTextReading(0, 0, listOf(OcrLine("x", android.graphics.Rect(0, 0, 1, 1), 0.5f))).lines.single().box shouldBe null
    }
}
