package app.hannun.core.domain.usecase

import app.hannun.core.domain.result.DomainResult
import kotlinx.coroutines.CancellationException

/**
 * Turns any storage exception into [failure] so errors never leak to the UI as crashes. The
 * enclosing transaction has already rolled back when the exception reaches this point.
 */
internal suspend fun <V, E> guardStorage(
    failure: E,
    block: suspend () -> DomainResult<V, E>,
): DomainResult<V, E> =
    try {
        block()
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (
        @Suppress("TooGenericExceptionCaught") failureCause: Exception,
    ) {
        DomainResult.Err(failure)
    }
