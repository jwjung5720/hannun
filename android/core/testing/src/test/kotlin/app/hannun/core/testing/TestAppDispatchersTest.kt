package app.hannun.core.testing

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.jupiter.api.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class TestAppDispatchersTest {
    @Test
    fun `all dispatchers share one scheduler so delays use virtual time`() =
        runTest {
            val dispatchers = TestAppDispatchers(StandardTestDispatcher(testScheduler))

            val before = currentTime
            withContext(dispatchers.io) { delay(4_000) }
            withContext(dispatchers.default) { delay(250) }

            (currentTime - before) shouldBe 4_250
        }

    @Test
    fun `a timer started on a dispatcher can be advanced deterministically`() =
        runTest {
            val dispatchers = TestAppDispatchers(StandardTestDispatcher(testScheduler))
            var fired = false

            launch(dispatchers.main) {
                delay(4_000)
                fired = true
            }
            advanceTimeBy(3_999)
            fired shouldBe false
            advanceTimeBy(2)
            testScheduler.runCurrent()

            fired shouldBe true
        }
}
