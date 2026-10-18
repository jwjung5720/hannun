package app.hannun.app

import android.app.Application
import androidx.work.Configuration

class HannunApplication :
    Application(),
    Configuration.Provider {
    override fun onCreate() {
        super.onCreate()
        installBuildDiagnostics()
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(container.contentWorkerFactory).build()

    /** Process-wide composition root. Features receive their dependencies from here via factories. */
    val container: AppContainer by lazy { createAppContainer(this) }
}
