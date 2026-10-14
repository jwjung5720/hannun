package app.hannun.core.testing

import app.hannun.core.domain.port.Logger

/** [Logger] that evaluates and stores messages so tests can assert what would be logged. */
class RecordingLogger : Logger {
    data class Entry(
        val level: String,
        val tag: String,
        val message: String,
        val cause: Throwable? = null,
    )

    val entries = mutableListOf<Entry>()

    override fun debug(
        tag: String,
        message: () -> String,
    ) {
        entries += Entry("debug", tag, message())
    }

    override fun warn(
        tag: String,
        message: () -> String,
    ) {
        entries += Entry("warn", tag, message())
    }

    override fun error(
        tag: String,
        cause: Throwable?,
        message: () -> String,
    ) {
        entries += Entry("error", tag, message(), cause)
    }
}
