package app.hannun.core.testing

import app.hannun.core.domain.port.IdGenerator
import java.util.concurrent.atomic.AtomicInteger

/** Deterministic [IdGenerator]: `prefix-1`, `prefix-2`, ... Safe to call from several coroutines. */
class SequentialIdGenerator(
    private val prefix: String = "id",
) : IdGenerator {
    private val counter = AtomicInteger(0)

    override fun newId(): String = "$prefix-${counter.incrementAndGet()}"
}
