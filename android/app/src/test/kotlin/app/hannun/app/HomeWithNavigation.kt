package app.hannun.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.hannun.feature.home.HomeIntent
import app.hannun.feature.home.HomeScreen
import app.hannun.feature.home.HomeState
import app.hannun.feature.home.MainNavigation

/** Compose the same content + persistent navigation geometry as the app shell. */
@Composable
internal fun HomeWithNavigation(
    state: HomeState,
    onIntent: (HomeIntent) -> Unit,
    onSettings: () -> Unit,
    onExplore: () -> Unit = {},
) {
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) { HomeScreen(state, onIntent, onSettings, onExplore) }
        MainNavigation(false, {}, onExplore, !state.busy && !state.navigating)
    }
}
