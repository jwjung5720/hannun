package app.hannun.core.designsystem

import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource

enum class HannunSymbol(
    val resource: Int,
) {
    SEARCH(R.drawable.hannun_search),
    EXPLORE(R.drawable.hannun_compass),
    BACK(R.drawable.hannun_arrow_left),
    AUDIO(R.drawable.hannun_volume_2),
    LEARN(R.drawable.hannun_book_open),
    SETTINGS(R.drawable.hannun_settings_2),
    CLOSE(R.drawable.hannun_x),
    OPEN(R.drawable.hannun_arrow_up_right),
}

/** Verified Lucide vectors; the complete ISC notices are bundled in assets/licenses. */
@Composable
fun HannunIcon(
    symbol: HannunSymbol,
    description: String? = null,
    modifier: Modifier = Modifier,
) {
    Icon(painterResource(symbol.resource), description, modifier)
}
