package app.hannun.app

import android.app.Application

class HannunApplication : Application() {
    /** Process-wide composition root. Features receive their dependencies from here via factories. */
    val container: AppContainer by lazy { AppContainer(context = this) }
}
