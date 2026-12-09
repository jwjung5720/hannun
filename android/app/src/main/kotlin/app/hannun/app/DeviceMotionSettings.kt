package app.hannun.app

import android.content.ContentResolver
import android.database.ContentObserver
import android.os.Handler
import android.provider.Settings
import app.hannun.feature.learn.MotionMode

internal class DeviceMotionSettings(
    private val resolver: ContentResolver,
    private val handler: Handler,
) {
    fun observe(onChanged: (MotionMode) -> Unit): AutoCloseable {
        fun emit() {
            val scale = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
            onChanged(if (scale == 0f) MotionMode.REDUCED else MotionMode.FULL)
        }
        val observer =
            object : ContentObserver(handler) {
                override fun onChange(selfChange: Boolean) = emit()
            }
        resolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, observer)
        emit()
        return AutoCloseable { resolver.unregisterContentObserver(observer) }
    }
}
