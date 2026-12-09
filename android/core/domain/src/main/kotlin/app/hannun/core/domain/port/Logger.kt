package app.hannun.core.domain.port

/**
 * Outbound port: diagnostics.
 *
 * Messages are lambdas so release builds never build strings containing card text or session order
 * (PRD privacy rule). Implementations decide whether to evaluate them.
 */
interface Logger {
    fun debug(
        tag: String,
        message: () -> String,
    )

    fun warn(
        tag: String,
        message: () -> String,
    )

    fun error(
        tag: String,
        cause: Throwable?,
        message: () -> String,
    )
}

/** Null object used when no logger is wired; it never evaluates the message. */
object NoopLogger : Logger {
    override fun debug(
        tag: String,
        message: () -> String,
    ) = Unit

    override fun warn(
        tag: String,
        message: () -> String,
    ) = Unit

    override fun error(
        tag: String,
        cause: Throwable?,
        message: () -> String,
    ) = Unit
}
