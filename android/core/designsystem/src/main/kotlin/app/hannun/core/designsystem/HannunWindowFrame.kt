package app.hannun.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
fun HannunWindowFrame(
    insets: WindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout),
    content: @Composable () -> Unit,
) {
    Box(
        Modifier.fillMaxSize().background(LocalHannunPalette.current.background).windowInsetsPadding(insets),
    ) { content() }
}
