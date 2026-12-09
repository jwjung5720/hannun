package app.hannun.core.domain.port

/** Outbound port: source of unique identifiers (events, sessions). Never call `UUID.randomUUID()` directly. */
fun interface IdGenerator {
    fun newId(): String
}
