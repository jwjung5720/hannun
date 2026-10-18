package app.hannun.app

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable

internal fun createAppContainer(context: Context): AppContainer = AppContainer(context, clock = DebugTools.clock)

@Composable
internal fun currentInkTheme(): Boolean {
    val options by DebugTools.options.collectAsStateWithLifecycle()
    return options.inkTheme
}

internal fun imageModelForBuild(path: String): String =
    if (DebugTools.options.value.photoFailures) "file:///hannun-missing-debug-photo.webp" else path

@Composable
internal fun BuildToolsSection(
    container: AppContainer,
    nav: NavHostController,
) {
    DebugMenu(container) { nav.navigate("preview/$it") }
}

internal fun NavGraphBuilder.installBuildRoutes(
    container: AppContainer,
    nav: NavHostController,
) {
    composable("preview/{screen}") { entry ->
        DebugPreview(requireNotNull(entry.arguments?.getString("screen")), container) { nav.popBackStack() }
    }
}
