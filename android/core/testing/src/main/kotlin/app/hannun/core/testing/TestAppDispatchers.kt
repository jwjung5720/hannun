package app.hannun.core.testing

import app.hannun.core.domain.port.AppDispatchers
import kotlinx.coroutines.CoroutineDispatcher

/** Routes every dispatcher to one test dispatcher so virtual time controls the whole app under test. */
class TestAppDispatchers(
    dispatcher: CoroutineDispatcher,
) : AppDispatchers {
    override val io: CoroutineDispatcher = dispatcher
    override val default: CoroutineDispatcher = dispatcher
    override val main: CoroutineDispatcher = dispatcher
}
