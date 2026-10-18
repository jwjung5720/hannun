package app.hannun.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.TextLayoutResult
import java.io.File
import kotlin.math.abs

/** Paragraph constraint width can exceed a wrap-content Text node even when every drawn line fits. */
internal fun textFitsLayout(layout: TextLayoutResult): Boolean =
    !layout.multiParagraph.didExceedMaxLines &&
        layout.multiParagraph.height <= layout.size.height + 1f &&
        (0 until layout.lineCount).all { line ->
            !layout.isLineEllipsized(line) && layout.getLineLeft(line) >= -1f && layout.getLineRight(line) <= layout.size.width + 1f
        }

internal fun verifyNativeSnapshot(
    compose: ComposeContentTestRule,
    filename: String,
) {
    val actual = compose.onRoot().captureToImage().asAndroidBitmap()
    val output = File(requireNotNull(System.getProperty("hannun.snapshotOutput")), filename)
    output.parentFile!!.mkdirs()
    output.outputStream().use { actual.compress(Bitmap.CompressFormat.PNG, 100, it) }
    val baseline = File(requireNotNull(System.getProperty("hannun.snapshotRoot")), filename)
    if (System.getProperty("hannun.updateSnapshots") == "true") output.copyTo(baseline, overwrite = true)
    check(baseline.isFile) { "Missing reviewed baseline: $baseline" }
    val expected = requireNotNull(BitmapFactory.decodeFile(baseline.path))
    check(expected.width == actual.width && expected.height == actual.height)
    val pixels = IntArray(actual.width * actual.height)
    val reference = IntArray(pixels.size)
    actual.getPixels(pixels, 0, actual.width, 0, 0, actual.width, actual.height)
    expected.getPixels(reference, 0, actual.width, 0, 0, actual.width, actual.height)
    val changed =
        pixels.indices.count { index ->
            intArrayOf(0, 8, 16).any { shift -> abs((pixels[index] shr shift and 255) - (reference[index] shr shift and 255)) > 8 }
        }
    check(changed.toDouble() / pixels.size <= 0.01) { "Native snapshot differs: $output" }
}
