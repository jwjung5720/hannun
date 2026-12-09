package app.hannun.app

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Density
import app.hannun.core.designsystem.HannunTheme
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.GalleryPhoto
import app.hannun.core.domain.model.SignTranslation
import app.hannun.core.domain.usecase.TranslationError
import app.hannun.feature.gallery.GalleryIntent
import app.hannun.feature.gallery.GalleryScreen
import app.hannun.feature.gallery.GalleryState
import app.hannun.feature.gallery.GalleryTranslation
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-w360dp-h640dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GalleryTranslationScreenTest {
    @get:Rule val compose = createComposeRule()
    private val photo = GalleryPhoto("a.jpg", Instant.parse("2026-11-01T09:00:00Z"), "영업시간")
    private val request = GalleryIntent.Translate(photo.photo, "영업시간", AppLanguage.EN)

    private fun show(
        translation: GalleryTranslation = GalleryTranslation(),
        large: Boolean = false,
        action: (GalleryIntent) -> Unit = {},
    ) {
        compose.setContent {
            HannunTheme {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, if (large) 2f else 1f)) {
                    GalleryScreen(
                        GalleryState(
                            loading = false,
                            photos = listOf(photo),
                            latestPhoto = photo.photo,
                            canTranslate = true,
                            translation = translation,
                        ),
                        action,
                        {},
                        {},
                        {},
                        { _, _, _, modifier -> Box(modifier) },
                    )
                }
            }
        }
    }

    @Test fun `corrected text is sent with English target and old result is hidden`() {
        var action: GalleryIntent? = null
        show(GalleryTranslation(request, result = SignTranslation("영업시간", "Opening hours", AppLanguage.EN))) { action = it }
        compose.onNodeWithText("Opening hours").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("translation-input").performScrollTo().performTextReplacement("출구")
        compose.onNodeWithText("Opening hours").assertDoesNotExist()
        compose.onNodeWithText("Translate with Google").performScrollTo().performClick()
        action shouldBe GalleryIntent.Translate(photo.photo, "출구", AppLanguage.EN)
    }

    @Test fun `missing model requires confirmation before download`() {
        var action: GalleryIntent? = null
        show(GalleryTranslation(request, error = TranslationError.MODEL_REQUIRED)) { action = it }
        compose.onNodeWithText("Download and translate").performScrollTo().performClick()
        action shouldBe null
        compose.onNodeWithText("Download over Wi-Fi").performClick()
        action shouldBe request.copy(allowDownload = true)
    }

    @Test
    @Config(qualifiers = "ja-w360dp-h640dp-mdpi")
    fun `Japanese at large font hides stale English result and requests Japanese`() {
        var action: GalleryIntent? = null
        show(GalleryTranslation(request, result = SignTranslation("영업시간", "Opening hours", AppLanguage.EN)), large = true) { action = it }
        compose.onNodeWithText("Opening hours").assertDoesNotExist()
        compose.onNodeWithText("Google で翻訳").performScrollTo().performClick()
        action shouldBe request.copy(language = AppLanguage.JA)
    }
}
