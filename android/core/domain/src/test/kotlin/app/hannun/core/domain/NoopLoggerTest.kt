package app.hannun.core.domain

import app.hannun.core.domain.port.NoopLogger
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class NoopLoggerTest {
    @Test
    fun `never evaluates message lambdas so card text cannot leak into logs`() {
        var evaluated = false

        NoopLogger.debug("tag") {
            evaluated = true
            "x"
        }
        NoopLogger.warn("tag") {
            evaluated = true
            "x"
        }
        NoopLogger.error("tag", null) {
            evaluated = true
            "x"
        }

        evaluated shouldBe false
    }
}
