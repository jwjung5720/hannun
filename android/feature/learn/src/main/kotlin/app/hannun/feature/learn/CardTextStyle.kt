package app.hannun.feature.learn

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.intl.LocaleList
import app.hannun.core.designsystem.HannunLatin
import app.hannun.core.domain.model.AppLanguage

/** A fallback card is a complete English explanation, including its font and locale hints. */
internal fun TextStyle.forCard(card: CardUi): TextStyle =
    copy(
        localeList = LocaleList(card.contentLanguage.tag),
        fontFamily = if (card.contentLanguage == AppLanguage.JA) FontFamily.SansSerif else HannunLatin,
    )
