package app.hannun.core.domain.fixture

import java.time.Clock
import java.time.LocalDate

// Comments may mention LocalDate.now() or Instant.now() or Dispatchers.IO without being violations.
/** KDoc: never call System.currentTimeMillis() or UUID.randomUUID() directly. */
class Clean(private val clock: Clock) {
    fun today(): LocalDate = LocalDate.now(clock)
}
