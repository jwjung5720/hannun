package app.hannun.core.domain.rules

import app.hannun.core.domain.model.SignTextLine
import app.hannun.core.domain.model.SignTextReading

/**
 * Picks the sign lettering out of everything OCR found: Korean lines whose glyphs are at least 2% of
 * the photo's short side. On 100 public sign photos (docs/sign-text-focus.md) this kept 91% of the
 * annotated sign text and dropped 65% of the other lines. Lines the reader scored below 0.3 are shown
 * but not chosen: that dropped 36 of 96 misread sign lines while losing 3 of 44 exact ones. Learners
 * cannot be expected to correct Korean, so unsure sign lines lead to a retake suggestion instead.
 */
object SignTextFocus {
    const val MIN_GLYPH_SHARE = 0.02f
    const val MIN_CONFIDENCE = 0.3f
    private val hangul = Regex("[가-힣]")

    fun preselect(reading: SignTextReading): SignTextReading {
        if (reading.lines.none { it.box != null }) return reading.copy(lines = reading.lines.map { it.copy(selected = true) })
        val candidates = reading.lines.map { isKorean(it) && !isUncertain(it) }
        val large = reading.lines.mapIndexed { index, line -> candidates[index] && isLarge(line, reading) }
        // A close-up of small print has no large lettering; then all sure Korean lines are the sign.
        val chosen = if (large.any { it }) large else candidates
        return reading.copy(lines = reading.lines.mapIndexed { index, line -> line.copy(selected = chosen[index]) })
    }

    fun toggle(
        reading: SignTextReading,
        index: Int,
        selected: Boolean,
    ): SignTextReading {
        if (index !in reading.lines.indices) return reading
        return reading.copy(lines = reading.lines.mapIndexed { i, line -> if (i == index) line.copy(selected = selected) else line })
    }

    fun isUncertain(line: SignTextLine): Boolean = line.confidence?.let { it < MIN_CONFIDENCE } ?: false

    /** True when Korean sign-sized lettering was read unsurely; small print and English never trigger it. */
    fun hasUncertain(reading: SignTextReading): Boolean = reading.lines.any { isKorean(it) && isUncertain(it) && isLarge(it, reading) }

    private fun isKorean(line: SignTextLine) = hangul.containsMatchIn(line.text)

    private fun isLarge(
        line: SignTextLine,
        reading: SignTextReading,
    ): Boolean {
        val box = line.box ?: return true
        val short = minOf(reading.width, reading.height)
        if (short <= 0) return true
        val glyph = minOf((box.right - box.left) * reading.width, (box.bottom - box.top) * reading.height)
        // Small tolerance for float rounding of boxes that sit exactly on the threshold.
        return glyph + 0.01f >= MIN_GLYPH_SHARE * short
    }
}
