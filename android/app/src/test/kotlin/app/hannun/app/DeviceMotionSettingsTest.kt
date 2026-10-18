package app.hannun.app

import android.os.Handler
import android.os.Looper
import android.provider.Settings
import app.hannun.feature.learn.MotionMode
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DeviceMotionSettingsTest {
    @Test
    fun `system motion scale is observed immediately and unsubscribed when the route closes`() {
        val resolver = RuntimeEnvironment.getApplication().contentResolver
        val uri = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        val modes = mutableListOf<MotionMode>()
        val observer = DeviceMotionSettings(resolver, Handler(Looper.getMainLooper())).observe { modes += it }
        modes.shouldContainExactly(MotionMode.REDUCED)
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        // The real settings provider notifies observers; emulate that notification in Robolectric.
        resolver.notifyChange(uri, null)
        shadowOf(Looper.getMainLooper()).idle()
        modes.last() shouldBe MotionMode.FULL
        observer.close()
        val before = modes.toList()
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        resolver.notifyChange(uri, null)
        shadowOf(Looper.getMainLooper()).idle()
        modes shouldBe before
    }
}
