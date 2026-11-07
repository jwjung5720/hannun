package app.hannun.app

import android.content.Context
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.lifecycleScope
import app.hannun.core.designsystem.HannunTheme
import app.hannun.core.designsystem.HannunWindowFrame
import app.hannun.core.designsystem.applyHannunImmersiveMode
import app.hannun.core.domain.model.AppLanguage
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase.withAppResourceLocale())
    }

    override fun onResume() {
        super.onResume()
        window.applyHannunImmersiveMode()
        lifecycleScope.launch { (application as HannunApplication).container.appLanguageController.synchronize() }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) window.applyHannunImmersiveMode()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        window.applyHannunImmersiveMode()
        setContent {
            HannunTheme(
                ink = currentInkTheme(),
                japanese = LocalConfiguration.current.resolveAppLanguage() == AppLanguage.JA,
            ) {
                HannunWindowFrame {
                    HannunApp((application as HannunApplication).container)
                }
            }
        }
    }
}
