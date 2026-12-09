package app.hannun.feature.home

import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import app.hannun.core.designsystem.HannunIcon
import app.hannun.core.designsystem.HannunSymbol
import app.hannun.core.designsystem.LocalHannunPalette

@Composable
fun MainNavigation(
    guideSelected: Boolean,
    onLearn: () -> Unit,
    onGuide: () -> Unit,
    enabled: Boolean = true,
    onGallery: (() -> Unit)? = null,
    gallerySelected: Boolean = false,
) {
    val palette = LocalHannunPalette.current
    val colors =
        NavigationBarItemDefaults.colors(
            selectedIconColor = palette.primary,
            selectedTextColor = palette.primary,
            indicatorColor = palette.primarySoft,
            unselectedIconColor = palette.muted,
            unselectedTextColor = palette.muted,
        )
    NavigationBar(containerColor = palette.surface) {
        NavigationBarItem(
            selected = !guideSelected && !gallerySelected,
            onClick = onLearn,
            icon = { HannunIcon(HannunSymbol.LEARN) },
            label = { Text(stringResource(R.string.home_learn_tab)) },
            enabled = enabled,
            colors = colors,
        )
        NavigationBarItem(
            selected = guideSelected,
            onClick = onGuide,
            icon = { HannunIcon(HannunSymbol.EXPLORE) },
            label = { Text(stringResource(R.string.home_explore_tab)) },
            enabled = enabled,
            colors = colors,
        )
        onGallery?.let {
            NavigationBarItem(
                selected = gallerySelected,
                onClick = it,
                icon = { Icon(painterResource(R.drawable.home_gallery), null) },
                label = { Text(stringResource(R.string.home_gallery_tab)) },
                enabled = enabled,
                colors = colors,
            )
        }
    }
}
