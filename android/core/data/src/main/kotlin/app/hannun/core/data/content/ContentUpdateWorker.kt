package app.hannun.core.data.content

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequest
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import app.hannun.core.domain.model.ContentUpdateFailure
import app.hannun.core.domain.model.ContentUpdateState
import app.hannun.core.domain.port.ContentUpdater
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

fun contentUpdateRequest(): PeriodicWorkRequest =
    PeriodicWorkRequestBuilder<ContentUpdateWorker>(1, TimeUnit.DAYS)
        .setConstraints(
            Constraints
                .Builder()
                .setRequiredNetworkType(NetworkType.UNMETERED)
                .setRequiresCharging(true)
                .build(),
        ).build()

fun scheduleContentUpdates(context: Context) {
    WorkManager.getInstance(context).enqueueUniquePeriodicWork("content-update", ExistingPeriodicWorkPolicy.KEEP, contentUpdateRequest())
}

class ContentUpdateWorker(
    context: Context,
    parameters: WorkerParameters,
    private val updater: ContentUpdater,
    private val prepare: suspend () -> Unit,
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        try {
            prepare()
            updater.check()
            return when (val state = updater.state.value) {
                is ContentUpdateState.Failed ->
                    if (state.reason == ContentUpdateFailure.NETWORK &&
                        runAttemptCount < 2
                    ) {
                        Result.retry()
                    } else {
                        Result.failure()
                    }
                else -> Result.success()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return Result.failure()
        }
    }
}

class ContentUpdateWorkerFactory(
    private val updater: ContentUpdater,
    private val prepare: suspend () -> Unit,
) : WorkerFactory() {
    override fun createWorker(
        appContext: Context,
        workerClassName: String,
        workerParameters: WorkerParameters,
    ): ListenableWorker? =
        if (workerClassName ==
            ContentUpdateWorker::class.java.name
        ) {
            ContentUpdateWorker(appContext, workerParameters, updater, prepare)
        } else {
            null
        }
}
