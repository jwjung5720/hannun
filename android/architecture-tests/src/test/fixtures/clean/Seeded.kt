package app.hannun.core.domain.fixture

import java.time.Clock
import java.time.LocalDate
import kotlin.random.Random

class Seeded(private val clock: Clock) {
    fun order(items: List<Int>, seed: Long) = items.shuffled(Random(seed))

    fun today(): LocalDate = LocalDate.now(clock)
}
