package app.hannun.core.data

import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.testing.TestListenableWorkerBuilder
import app.hannun.core.data.content.ContentUpdateWorker
import app.hannun.core.data.content.ContentUpdateWorkerFactory
import app.hannun.core.data.content.contentUpdateRequest
import app.hannun.core.domain.model.ContentUpdateFailure
import app.hannun.core.domain.model.ContentUpdateState
import app.hannun.core.domain.port.ContentUpdater
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(ContractRunner::class)
@Config(sdk = [35])
class ContentUpdateWorkerTest {
    @Test
    fun `periodic updates require unmetered networking and charging once per day`() {
        val spec = contentUpdateRequest().workSpec
        spec.constraints.requiredNetworkType shouldBe NetworkType.UNMETERED
        spec.constraints.requiresCharging() shouldBe true
        spec.intervalDuration shouldBe TimeUnit.DAYS.toMillis(1)
    }

    @Test
    fun `a worker prepares storage before checking and retries only transient network failures`(): Unit =
        runBlocking {
            val calls = mutableListOf<String>()
            val state = MutableStateFlow<ContentUpdateState>(ContentUpdateState.Idle)
            val updater =
                object : ContentUpdater {
                    override val state = state

                    override suspend fun check() {
                        calls += "check"
                        state.value = ContentUpdateState.Failed(ContentUpdateFailure.NETWORK)
                    }
                }
            val factory = ContentUpdateWorkerFactory(updater) { calls += "prepare" }
            val worker =
                TestListenableWorkerBuilder<ContentUpdateWorker>(
                    RuntimeEnvironment.getApplication(),
                ).setWorkerFactory(factory).build()
            worker.doWork() shouldBe ListenableWorker.Result.retry()
            calls shouldBe listOf("prepare", "check")
        }
}
