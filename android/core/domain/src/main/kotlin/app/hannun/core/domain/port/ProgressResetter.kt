package app.hannun.core.domain.port

interface ProgressResetter {
    /** Atomically removes learning progress, sessions and events; keeps settings and content. */
    suspend fun resetProgress()
}
