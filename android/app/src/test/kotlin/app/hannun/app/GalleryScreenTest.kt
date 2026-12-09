package app.hannun.app

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import app.hannun.core.designsystem.HannunTheme
import app.hannun.core.domain.model.GalleryPhoto
import app.hannun.feature.gallery.GalleryImage
import app.hannun.feature.gallery.GalleryIntent
import app.hannun.feature.gallery.GalleryScreen
import app.hannun.feature.gallery.GalleryState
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
class GalleryScreenTest {
    @get:Rule val compose = createComposeRule()
    private val item = GalleryPhoto("a.jpg", Instant.parse("2026-11-01T09:00:00Z"), "출구\n화장실")
    private val image: GalleryImage = { _, _, _, modifier -> Box(modifier) }

    @Test fun `restoring the gallery keeps the selected photo instead of reopening the last capture`() {
        val second = item.copy(photo = "b.jpg", recognizedText = "두 번째 사진")
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            HannunTheme {
                GalleryScreen(GalleryState(loading = false, photos = listOf(item, second), latestPhoto = item.photo), {}, {}, {}, {}, image)
            }
        }
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithTag("gallery-photo-b.jpg").performScrollTo().performClick()
        compose.onNodeWithText("두 번째 사진").performScrollTo().assertIsDisplayed()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("두 번째 사진").performScrollTo().assertIsDisplayed()
    }

    @Test fun `empty gallery explains automatic saving and offers capture and picker`() {
        var camera = false
        var picker = false
        compose.setContent {
            HannunTheme {
                GalleryScreen(
                    GalleryState(loading = false),
                    {},
                    {},
                    { camera = true },
                    { picker = true },
                    image,
                )
            }
        }
        compose.onNodeWithText("No photos yet").assertIsDisplayed()
        compose.onNodeWithText("Take a photo").performClick()
        compose.onNodeWithText("Choose a photo").performClick()
        camera shouldBe true
        picker shouldBe true
    }

    @Test fun `photo detail shows raw Korean OCR and deletion requires confirmation`() {
        var last: GalleryIntent? = null
        compose.setContent {
            HannunTheme {
                GalleryScreen(
                    GalleryState(loading = false, photos = listOf(item), canRead = true),
                    { last = it },
                    {},
                    {},
                    {},
                    image,
                )
            }
        }
        compose.onNodeWithTag("gallery-photo-a.jpg").performClick()
        compose.onNodeWithText("출구\n화장실").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Delete photo").performScrollTo().performClick()
        last shouldBe null
        compose.onNodeWithText("Delete").performClick()
        last shouldBe GalleryIntent.Delete("a.jpg")
    }

    @Test fun `detail offers photo enlargement and reading without a card match`() {
        var last: GalleryIntent? = null
        compose.setContent {
            HannunTheme {
                GalleryScreen(GalleryState(loading = false, photos = listOf(item.copy(recognizedText = null)), canRead = true), {
                    last =
                        it
                }, {}, {}, {}, image)
            }
        }
        compose.onNodeWithTag("gallery-photo-a.jpg").performClick()
        compose.onNodeWithText("Read Korean in this photo").performScrollTo().performClick()
        last shouldBe GalleryIntent.Read("a.jpg")
        compose.onNodeWithText("Enlarge photo").performScrollTo().performClick()
        compose.onNodeWithTag("gallery-zoom").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ja-w360dp-h640dp-mdpi")
    fun `Japanese detail actions remain reachable at 200 percent text size`() {
        compose.setContent {
            HannunTheme(japanese = true) {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                    GalleryScreen(GalleryState(loading = false, photos = listOf(item), canRead = true), {}, {}, {}, {}, image)
                }
            }
        }
        compose.onNodeWithTag("gallery-photo-a.jpg").performScrollTo().performClick()
        compose.onNodeWithText("写真を拡大").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("写真を削除").performScrollTo().assertIsDisplayed()
    }
}
