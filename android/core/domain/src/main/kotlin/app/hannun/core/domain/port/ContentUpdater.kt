package app.hannun.core.domain.port

import app.hannun.core.domain.model.ContentUpdateState
import kotlinx.coroutines.flow.StateFlow

interface ContentUpdater {
    val state: StateFlow<ContentUpdateState>

    suspend fun check()
}
