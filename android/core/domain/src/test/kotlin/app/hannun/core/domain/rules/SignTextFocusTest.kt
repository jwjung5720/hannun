package app.hannun.core.domain.rules

import app.hannun.core.domain.model.GalleryPhoto
import app.hannun.core.domain.model.SignTextLine
import app.hannun.core.domain.model.SignTextReading
import app.hannun.core.domain.model.TextBox
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.time.Instant

class SignTextFocusTest {
    // A 4000x3000 photo: the short side is 3000 px, so the 2% threshold is a 60 px glyph.
    private fun line(
        text: String,
        left: Float,
        top: Float,
        widthPx: Int,
        heightPx: Int,
    ) = SignTextLine(text, TextBox(left, top, left + widthPx / 4000f, top + heightPx / 3000f))

    private fun reading(vararg lines: SignTextLine) = SignTextReading(lines.toList(), 4000, 3000)

    @Test fun `keeps large Korean sign lines and drops English and small print`() {
        val focused =
            SignTextFocus.preselect(
                reading(
                    line("버스정류장", 0.1f, 0.2f, 1800, 300),
                    line("BUS STOP", 0.1f, 0.4f, 1200, 200),
                    line("서울시 중구 세종대로 110", 0.1f, 0.8f, 900, 40),
                    line("T.02-123-4567", 0.1f, 0.9f, 500, 40),
                ),
            )
        focused.lines.map { it.selected } shouldBe listOf(true, false, false, false)
    }

    @Test fun `a single large syllable such as a pharmacy sign is kept`() {
        SignTextFocus
            .preselect(reading(line("약", 0.4f, 0.1f, 300, 300)))
            .lines
            .single()
            .selected shouldBe true
    }

    @Test fun `vertical text is measured by its narrow side`() {
        val tall = line("국밥", 0.8f, 0.1f, 50, 900)
        val wide = line("국밥", 0.1f, 0.1f, 120, 900)
        SignTextFocus.preselect(reading(tall, wide)).lines.map { it.selected } shouldBe listOf(false, true)
    }

    @Test fun `exactly two percent of the short side is kept`() {
        val sign = line("버스정류장", 0.1f, 0.5f, 1800, 300)
        SignTextFocus.preselect(reading(sign, line("출구", 0.1f, 0.1f, 400, 60))).lines[1].selected shouldBe true
        SignTextFocus.preselect(reading(sign, line("출구", 0.1f, 0.1f, 400, 59))).lines[1].selected shouldBe false
    }

    @Test fun `when only small Korean exists every Korean line stays selected`() {
        val focused = SignTextFocus.preselect(reading(line("영업시간", 0.1f, 0.1f, 300, 30), line("OPEN", 0.1f, 0.2f, 200, 30)))
        focused.lines.map { it.selected } shouldBe listOf(true, false)
    }

    @Test fun `lines without geometry keep the old behaviour of showing every line`() {
        val legacy = SignTextReading(listOf(SignTextLine("출구"), SignTextLine("EXIT")))
        SignTextFocus.preselect(legacy).lines.map { it.selected } shouldBe listOf(true, true)
    }

    @Test fun `toggle changes only the chosen line and ignores an unknown index`() {
        val focused = SignTextFocus.preselect(reading(line("출구", 0.1f, 0.1f, 400, 300), line("EXIT", 0.1f, 0.5f, 400, 300)))
        val toggled = SignTextFocus.toggle(focused, 1, true)
        toggled.lines.map { it.selected } shouldBe listOf(true, true)
        SignTextFocus.toggle(focused, 5, true) shouldBe focused
        SignTextFocus.toggle(focused, -1, true) shouldBe focused
    }

    @Test fun `sign text joins selected lines and falls back to the stored OCR text`() {
        val reading = reading(line("버스정류장", 0.1f, 0.1f, 1800, 300), line("BUS", 0.1f, 0.5f, 400, 300))
        val photo = GalleryPhoto("a.jpg", Instant.EPOCH, "버스정류장\nBUS", SignTextFocus.preselect(reading))
        photo.signText shouldBe "버스정류장"
        GalleryPhoto("a.jpg", Instant.EPOCH, "출구").signText shouldBe "출구"
        GalleryPhoto("a.jpg", Instant.EPOCH).signText shouldBe null
        photo.copy(reading = SignTextFocus.toggle(photo.reading!!, 0, false)).signText shouldBe ""
    }
}
