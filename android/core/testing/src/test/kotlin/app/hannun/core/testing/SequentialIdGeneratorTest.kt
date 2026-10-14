package app.hannun.core.testing

import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.jupiter.api.Test

class SequentialIdGeneratorTest {
    @Test
    fun `produces predictable increasing ids`() {
        val ids = SequentialIdGenerator()

        listOf(ids.newId(), ids.newId(), ids.newId()) shouldBe listOf("id-1", "id-2", "id-3")
    }

    @Test
    fun `prefix distinguishes generators`() {
        SequentialIdGenerator("event").newId() shouldBe "event-1"
        SequentialIdGenerator("event").newId() shouldNotBe SequentialIdGenerator("session").newId()
    }

    @Test
    fun `ids are never reused`() {
        val ids = SequentialIdGenerator()

        val generated = List(100) { ids.newId() }

        generated.toSet().size shouldBe 100
    }
}
