package app.hannun.core.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

val LocalHannunPalette = staticCompositionLocalOf { HannunPalettes.Peach }

@OptIn(ExperimentalTextApi::class)
private fun bundledFamily(resource: Int): FontFamily =
    FontFamily(
        listOf(400, 500, 600, 700, 800).map { weight ->
            Font(resource, weight = FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))
        },
    )

val HannunLatin: FontFamily = bundledFamily(R.font.plus_jakarta_sans)
val HannunKorean: FontFamily = bundledFamily(R.font.hannun_korean)

private fun typography(japanese: Boolean): Typography {
    val family = if (japanese) FontFamily.SansSerif else HannunLatin

    fun style(
        size: Int,
        weight: FontWeight = FontWeight.Normal,
        heading: Boolean = false,
    ) = TextStyle(
        fontFamily = family,
        fontWeight = weight,
        fontSize = size.sp,
        lineHeight =
            (
                size *
                    if (japanese) {
                        1.6
                    } else if (heading) {
                        1.1
                    } else {
                        1.5
                    }
            ).sp,
        letterSpacing = if (heading && !japanese) (-0.03).em else 0.sp,
        lineHeightStyle =
            LineHeightStyle(
                LineHeightStyle.Alignment.Center,
                if (heading) LineHeightStyle.Trim.Both else LineHeightStyle.Trim.None,
            ),
        platformStyle = PlatformTextStyle(includeFontPadding = false),
        localeList = LocaleList(if (japanese) "ja" else "en"),
        lineBreak =
            if (!japanese) {
                LineBreak.Simple
            } else if (heading) {
                LineBreak.Heading
            } else {
                LineBreak.Paragraph
            },
    )
    return Typography(
        displayLarge = style(44, FontWeight.ExtraBold, true),
        displayMedium = style(36, FontWeight.ExtraBold, true),
        displaySmall = style(32, FontWeight.ExtraBold, true),
        headlineLarge = style(32, FontWeight.ExtraBold, true),
        headlineMedium = style(28, FontWeight.ExtraBold, true),
        headlineSmall = style(24, FontWeight.ExtraBold, true),
        titleLarge = style(20, FontWeight.Bold),
        titleMedium = style(16, FontWeight.Bold).copy(lineHeight = if (japanese) 25.6.sp else 24.sp),
        titleSmall = style(14, FontWeight.Bold).copy(lineHeight = if (japanese) 22.4.sp else 21.sp),
        bodyLarge = style(16).copy(lineHeight = if (japanese) 25.6.sp else 24.sp),
        bodyMedium = style(15),
        bodySmall = style(13),
        labelLarge = style(14, FontWeight.Bold).copy(lineHeight = if (japanese) 22.4.sp else 21.sp),
        labelMedium = style(12, FontWeight.Bold),
        labelSmall = style(11, FontWeight.Bold),
    )
}

@Composable
fun HannunTheme(
    ink: Boolean = false,
    japanese: Boolean = false,
    content: @Composable () -> Unit,
) {
    val palette = if (ink) HannunPalettes.Ink else HannunPalettes.FieldGuide
    CompositionLocalProvider(LocalHannunPalette provides palette, LocalContentColor provides palette.onSurface) {
        MaterialTheme(
            colorScheme =
                lightColorScheme(
                    primary = palette.primary,
                    onPrimary = palette.onPrimary,
                    primaryContainer = palette.primarySoft,
                    onPrimaryContainer = palette.brandInk,
                    secondary = palette.secondary,
                    onSecondary = palette.onSecondary,
                    secondaryContainer = palette.secondarySoft,
                    onSecondaryContainer = palette.brandInk,
                    background = palette.background,
                    onBackground = palette.onSurface,
                    surface = palette.surface,
                    onSurface = palette.onSurface,
                    onSurfaceVariant = palette.muted,
                    outline = palette.outline,
                    outlineVariant = palette.border,
                    error = palette.error,
                ),
            typography = typography(japanese),
            shapes =
                Shapes(
                    small = RoundedCornerShape(8.dp),
                    medium = RoundedCornerShape(HannunRadii.Control),
                    large = RoundedCornerShape(HannunRadii.Card),
                    extraLarge = RoundedCornerShape(HannunRadii.Sheet),
                ),
            content = content,
        )
    }
}
