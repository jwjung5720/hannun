package app.hannun.app

import android.content.Context
import android.graphics.Rect
import android.net.Uri
import app.hannun.core.domain.model.SignTextLine
import app.hannun.core.domain.model.SignTextReading
import app.hannun.core.domain.model.TextBox
import app.hannun.core.domain.port.SignTextReader
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.common.MlKit
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Bundled ML Kit Korean model: recognition runs on the device and the photo is not uploaded.
 * ML Kit itself may send anonymous diagnostics (see docs/feature-implementation-report-2026-10-31.md).
 */
internal class MlKitSignTextReader(
    private val context: Context,
    private val photoFile: (String) -> File?,
    private val io: CoroutineDispatcher,
) : SignTextReader {
    private val recognizer by lazy {
        TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())
    }

    override suspend fun read(photo: String): List<String> = readSign(photo).lines.map { it.text }

    override suspend fun readSign(photo: String): SignTextReading =
        withContext(io) {
            val image = inputImage(photo)
            val lines =
                Tasks
                    .await(recognizer.process(image), TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    .textBlocks
                    .flatMap { block -> block.lines.map { it.text to it.boundingBox } }
            signTextReading(image.width, image.height, lines)
        }

    internal fun inputImage(photo: String): InputImage {
        val file = requireNotNull(photoFile(photo)) { "Photo is missing" }
        // InputImage also uses ML Kit services, before recognizer.process is evaluated.
        initializeOnce(context.applicationContext)
        return InputImage.fromFilePath(context, Uri.fromFile(file))
    }

    companion object {
        const val TIMEOUT_SECONDS = 20L
        private var initialized = false

        /** Replaces the removed MlKitInitProvider; nothing of ML Kit runs until a photo is read. */
        @Synchronized
        fun initializeOnce(context: Context) {
            if (initialized) return
            MlKit.initialize(context)
            initialized = true
        }
    }
}

/** ML Kit boxes are pixels of the input image; the gallery stores fractions so any display size can draw them. */
internal fun signTextReading(
    width: Int,
    height: Int,
    lines: List<Pair<String, Rect?>>,
): SignTextReading {
    val sized = width > 0 && height > 0

    fun fraction(
        value: Int,
        size: Int,
    ) = (value.coerceIn(0, size).toFloat() / size)
    return SignTextReading(
        lines.map { (text, rect) ->
            val box =
                rect?.takeIf { sized }?.let {
                    TextBox(fraction(it.left, width), fraction(it.top, height), fraction(it.right, width), fraction(it.bottom, height))
                }
            SignTextLine(text, box)
        },
        if (sized) width else 0,
        if (sized) height else 0,
    )
}
