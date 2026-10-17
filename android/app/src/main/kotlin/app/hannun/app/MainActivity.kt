package app.hannun.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import app.hannun.core.designsystem.HannunTheme
import app.hannun.core.domain.model.AppLanguage

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        setContent {
            HannunTheme(
                ink = BuildConfig.DEBUG && BuildConfig.HANNUN_INK_THEME,
                japanese = LocalConfiguration.current.resolveAppLanguage() == AppLanguage.JA,
            ) {
                HannunApp((application as HannunApplication).container)
            }
        }
    }
}
