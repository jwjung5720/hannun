package app.hannun.app

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class ReportMetadataTest {
    @Test
    fun `optional report metadata failure does not fail the learning screen`(): Unit =
        runTest {
            optionalReportVersion { error("pack unavailable") } shouldBe null
            optionalReportVersion { "base-1" } shouldBe "base-1"
        }

    @Test
    fun `report metadata loading propagates cancellation`(): Unit =
        runTest {
            var cancelled = false
            try {
                optionalReportVersion { throw CancellationException("route disposed") }
            } catch (_: CancellationException) {
                cancelled = true
            }
            cancelled shouldBe true
        }
}
