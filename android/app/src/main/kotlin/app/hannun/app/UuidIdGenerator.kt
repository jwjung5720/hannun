package app.hannun.app

import app.hannun.core.domain.port.IdGenerator
import java.util.UUID

/** Production adapter for the [IdGenerator] port: random (v4) UUID strings. */
class UuidIdGenerator : IdGenerator {
    override fun newId(): String = UUID.randomUUID().toString()
}
