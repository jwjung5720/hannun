package app.hannun.app

import android.content.Context
import android.net.Uri
import app.hannun.core.data.AndroidDiscoveryPhotos
import app.hannun.core.domain.port.SignTextReader
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * Bundled ML Kit Korean model: recognition runs on the device and the photo is not uploaded.
 * ML Kit itself may send anonymous diagnostics (see docs/feature-implementation-report-2026-10-31.md).
 */
internal class MlKitSignTextReader(
    private val context: Context,
    private val photos: AndroidDiscoveryPhotos,
    private val io: CoroutineDispatcher,
) : SignTextReader {
    private val recognizer by lazy { TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build()) }

    override suspend fun read(photo: String): List<String> =
        withContext(io) {
            val file = requireNotNull(photos.file(photo)) { "Photo is missing" }
            val image = InputImage.fromFilePath(context, Uri.fromFile(file))
            Tasks
                .await(recognizer.process(image), TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .textBlocks
                .flatMap { block -> block.lines.map { it.text } }
        }

    private companion object {
        const val TIMEOUT_SECONDS = 20L
    }
}
