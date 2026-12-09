package app.hannun.core.testing

import app.hannun.core.domain.port.Logger
import java.util.concurrent.CopyOnWriteArrayList

/** [Logger] that evaluates and stores messages so tests can assert what would be logged. */
class RecordingLogger : Logger {
    data class Entry(
        val level: String,
        val tag: String,
        val message: String,
        val cause: Throwable? = null,
    )

    private val recorded = CopyOnWriteArrayList<Entry>()

    /** Snapshot of everything logged so far, in order. */
    val entries: List<Entry> get() = recorded.toList()

    override fun debug(
        tag: String,
        message: () -> String,
    ) {
        recorded += Entry("debug", tag, message())
    }

    override fun warn(
        tag: String,
        message: () -> String,
    ) {
        recorded += Entry("warn", tag, message())
    }

    override fun error(
        tag: String,
        cause: Throwable?,
        message: () -> String,
    ) {
        recorded += Entry("error", tag, message(), cause)
    }
}
