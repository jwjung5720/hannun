package app.hannun.core.domain.model

/** Fractions (0..1) of the photo's width and height, as the text reader saw the photo. */
data class TextBox(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    init {
        require(left in 0f..1f && right in left..1f && top in 0f..1f && bottom in top..1f)
    }
}

/**
 * One recognized line. Selected lines are the sign text; the others stay available as "all text".
 * [confidence] is the reader's 0..1 score when it gives one.
 */
data class SignTextLine(
    val text: String,
    val box: TextBox? = null,
    val selected: Boolean = true,
    val confidence: Float? = null,
) {
    init {
        require(confidence == null || confidence in 0f..1f)
    }
}

/** Reader output with the pixel size its boxes refer to; 0 when the reader gives no geometry. */
data class SignTextReading(
    val lines: List<SignTextLine>,
    val width: Int = 0,
    val height: Int = 0,
) {
    init {
        require(width >= 0 && height >= 0)
    }
}
