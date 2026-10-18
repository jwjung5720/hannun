package app.hannun.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import app.hannun.core.designsystem.HannunTheme
import app.hannun.core.domain.model.AppLanguage
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    override fun onResume() {
        super.onResume()
        lifecycleScope.launch { (application as HannunApplication).container.appLanguageController.synchronize() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        setContent {
            HannunTheme(
                ink = currentInkTheme(),
                japanese = LocalConfiguration.current.resolveAppLanguage() == AppLanguage.JA,
            ) {
                HannunApp((application as HannunApplication).container)
            }
        }
    }
}
