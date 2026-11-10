package app.hannun.core.domain.rules

import app.hannun.core.domain.model.SignTextLine
import app.hannun.core.domain.model.SignTextReading

/**
 * Picks the sign lettering out of everything OCR found: Korean lines whose glyphs are at least 2% of
 * the photo's short side. On 100 public sign photos (docs/sign-text-focus.md) this kept 91% of the
 * annotated sign text and dropped 65% of the other lines. Learners can still toggle any line.
 */
object SignTextFocus {
    const val MIN_GLYPH_SHARE = 0.02f
    private val hangul = Regex("[가-힣]")

    fun preselect(reading: SignTextReading): SignTextReading {
        val korean = reading.lines.map { hangul.containsMatchIn(it.text) }
        if (reading.lines.none { it.box != null }) return reading.copy(lines = reading.lines.map { it.copy(selected = true) })
        val large = reading.lines.mapIndexed { index, line -> korean[index] && isLarge(line, reading) }
        // A close-up of small print has no large lettering; then all Korean lines are the sign.
        val chosen = if (large.any { it }) large else korean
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
