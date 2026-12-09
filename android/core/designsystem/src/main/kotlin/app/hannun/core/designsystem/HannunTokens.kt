package app.hannun.core.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class HannunPalette(
    val primary: Color,
    val onPrimary: Color,
    val primarySoft: Color,
    val brandInk: Color,
    val background: Color,
    val surface: Color = Color.White,
    val surfaceLow: Color = Color(0xFFF0F3EE),
    val onSurface: Color = Color(0xFF22382E),
    val muted: Color = Color(0xFF5E6D64),
    val border: Color = Color(0xFFDCE4DB),
    val outline: Color = Color(0xFF758276),
    val secondary: Color = Color(0xFF006C4F),
    val onSecondary: Color = Color.White,
    val secondarySoft: Color = Color(0xFFDCF5EA),
    val decorativeMint: Color = Color(0xFF7BDCB5),
    val largeAccent: Color = Color(0xFFE0694C),
    val error: Color = Color(0xFFA33232),
    val ratingAgain: Color = Color(0xFFF8BDA9),
    val onRatingAgain: Color = Color(0xFF632719),
    val ratingKnown: Color = Color(0xFFA3E2C9),
    val onRatingKnown: Color = Color(0xFF134E38),
    val audioSoft: Color = Color(0xFFEEE9F8),
    val audioInk: Color = Color(0xFF554A6E),
    val studyTag: Color = Color(0xFFFFF5E0),
    val onStudyTag: Color = Color(0xFF8A5D1E),
    val studyTagBorder: Color = Color(0xFFFFDA9E),
    val zoomSurface: Color = Color(0xFF19221E),
    val onZoomSurface: Color = Color.White,
    val zoomOutline: Color = Color(0xFF819487),
    val resultNote: Color = Color(0xFFFDF3DC),
    val onResultNote: Color = Color(0xFF6B4A12),
    val resultKnown: Color = Color(0xFF2D7A5C),
    val resultAgain: Color = Color(0xFFB8513A),
)

object HannunPalettes {
    val FieldGuide = HannunPalette(Color(0xFF174C3B), Color.White, Color(0xFFE5EFE8), Color(0xFF174C3B), Color(0xFFF8F9F5))
    val Peach = FieldGuide
    val Ink = HannunPalette(Color(0xFF9BAAF1), Color(0xFF001354), Color(0xFFE6EAFF), Color(0xFF4B5A9C), Color(0xFFF9F8FC))
}

object HannunSpacing {
    val Unit = 8.dp
    val Small = 16.dp
    val Screen = 24.dp
    val Large = 32.dp
    val Touch = 48.dp
    val Button = 56.dp
    val Header = 64.dp
    val MaximumWidth = 480.dp
}

object HannunRadii {
    val Control = 16.dp
    val Card = 20.dp
    val Sheet = 28.dp
}

object HannunMotion {
    const val SHORT = 160
    const val STANDARD = 220
}
