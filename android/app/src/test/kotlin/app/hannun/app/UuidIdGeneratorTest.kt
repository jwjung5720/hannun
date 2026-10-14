package app.hannun.app

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.util.UUID

class UuidIdGeneratorTest {
    @Test
    fun `produces valid random UUID strings`() {
        val id = UuidIdGenerator().newId()

        UUID.fromString(id).toString() shouldBe id
    }

    @Test
    fun `never repeats within a large batch`() {
        val ids = UuidIdGenerator()

        List(10_000) { ids.newId() }.toSet().size shouldBe 10_000
    }
}
