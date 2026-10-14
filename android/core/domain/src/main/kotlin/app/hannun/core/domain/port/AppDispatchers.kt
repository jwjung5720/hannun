package app.hannun.core.domain.port

import kotlinx.coroutines.CoroutineDispatcher

/** Outbound port: threading policy. Never reference `Dispatchers.*` from domain or feature code. */
interface AppDispatchers {
    val io: CoroutineDispatcher
    val default: CoroutineDispatcher
    val main: CoroutineDispatcher
}
