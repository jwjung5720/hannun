package app.hannun.app

import kotlinx.coroutines.CancellationException

/** Report annotations must never prevent learning or consume route cancellation. */
internal suspend fun optionalReportVersion(load: suspend () -> String): String? =
    try {
        load()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }
