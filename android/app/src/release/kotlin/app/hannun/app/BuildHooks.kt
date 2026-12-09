package app.hannun.app

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController

internal fun createAppContainer(context: Context): AppContainer = AppContainer(context)

@Composable
internal fun currentInkTheme(): Boolean = false

internal fun imageModelForBuild(path: String): String = path

@Suppress("UNUSED_PARAMETER")
@Composable
internal fun BuildToolsSection(
    container: AppContainer,
    nav: NavHostController,
) = Unit

@Suppress("UNUSED_PARAMETER")
internal fun NavGraphBuilder.installBuildRoutes(
    container: AppContainer,
    nav: NavHostController,
) = Unit
