package app.hannun.app

import android.graphics.Bitmap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import app.hannun.core.data.content.AssetPackSource
import app.hannun.core.data.content.PackContentRepository
import app.hannun.core.data.content.PackLoader
import app.hannun.core.data.content.PackValidator
import app.hannun.core.designsystem.HannunTheme
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.AudioState
import app.hannun.feature.home.LibraryState
import app.hannun.feature.home.SignLibraryScreen
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-w360dp-h800dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SignLibraryScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    @Config(sdk = [35], qualifiers = "en-w360dp-h640dp-mdpi")
    fun `sign audio remains immediately reachable on a short detail screen`(): Unit =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<android.content.Context>()
            val source = AssetPackSource(context.assets)
            val loader = PackLoader(source, PackValidator(1, strictLocales = false), Dispatchers.IO)
            val cards = DebugDraftContentRepository(PackContentRepository(loader), loader, source).cards(AppLanguage.EN)
            compose.setContent {
                HannunTheme {
                    SignLibraryScreen(LibraryState(cards, loading = false), {}, {}, {}, {}, {}, AudioState(), AppContainer(context).images)
                }
            }
            savePreview("sign-list", compose.onRoot().captureToImage().asAndroidBitmap())
            compose.onNodeWithText("Search signs").performTextInput("restroom")
            compose.onNodeWithText("화장실").performClick()
            compose.onNodeWithText("Hear the sign").assertIsDisplayed()
            savePreview("sign-detail", compose.onNode(isDialog()).captureToImage().asAndroidBitmap())
        }

    private fun savePreview(
        name: String,
        bitmap: Bitmap,
    ) {
        val output = File(requireNotNull(System.getProperty("hannun.snapshotOutput")), "$name-preview.png")
        output.parentFile!!.mkdirs()
        output.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    @Config(sdk = [35], qualifiers = "ja-w360dp-h640dp-mdpi")
    fun `Japanese guide remains usable on short screens at two hundred percent text size`(): Unit =
        runBlocking {
            val app = ApplicationProvider.getApplicationContext<android.content.Context>()
            val source = AssetPackSource(app.assets)
            val loader = PackLoader(source, PackValidator(1, strictLocales = false), Dispatchers.IO)
            val cards = DebugDraftContentRepository(PackContentRepository(loader), loader, source).cards(AppLanguage.EN)
            compose.setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
                    HannunTheme(japanese = true) {
                        SignLibraryScreen(LibraryState(cards, loading = false), {}, {}, {}, {}, {}, AudioState(), AppContainer(app).images)
                    }
                }
            }
            compose.onNodeWithTag("sign-list").performScrollToNode(hasText("화장실"))
            compose.onNodeWithText("화장실").assertIsDisplayed()
        }

    @Test
    fun `travelers find a sign and use its phrase without starting a review`(): Unit =
        runBlocking {
            val app = ApplicationProvider.getApplicationContext<android.content.Context>()
            val source = AssetPackSource(app.assets)
            val loader = PackLoader(source, PackValidator(1, strictLocales = false), Dispatchers.IO)
            val cards = DebugDraftContentRepository(PackContentRepository(loader), loader, source).cards(AppLanguage.EN)
            var played: String? = null
            var copied: String? = null
            compose.setContent {
                HannunTheme {
                    SignLibraryScreen(
                        LibraryState(cards = cards, loading = false),
                        {},
                        {},
                        { played = it.card.id.value },
                        {},
                        { copied = it },
                        AudioState(),
                        AppContainer(app).images,
                    )
                }
            }
            compose.onNodeWithText("Search signs").performTextInput("restroom")
            compose.onNodeWithText("화장실").performClick()
            compose.onNodeWithText("Where is the restroom?").assertIsDisplayed()
            compose.onNodeWithText("Hear the sign").performClick()
            played shouldBe "restroom"
            compose.onNodeWithText("Copy useful phrase").performClick()
            copied shouldBe "화장실 어디예요?\nWhere is the restroom?"
            compose.onNodeWithContentDescription("Close sign details").performClick()
            compose.onNodeWithText("Search signs").assertIsDisplayed()
        }

    @Test
    fun `search and selected sign survive saved state restoration`(): Unit =
        runBlocking {
            val app = ApplicationProvider.getApplicationContext<android.content.Context>()
            val source = AssetPackSource(app.assets)
            val loader = PackLoader(source, PackValidator(1, strictLocales = false), Dispatchers.IO)
            val cards = DebugDraftContentRepository(PackContentRepository(loader), loader, source).cards(AppLanguage.EN)
            val restore = StateRestorationTester(compose)
            restore.setContent {
                HannunTheme {
                    SignLibraryScreen(LibraryState(cards, loading = false), {}, {}, {}, {}, {}, AudioState(), AppContainer(app).images)
                }
            }
            compose.onNodeWithText("Search signs").performTextInput("restroom")
            compose.onNodeWithText("화장실").performClick()
            restore.emulateSavedInstanceStateRestore()
            compose.onNodeWithText("Where is the restroom?").assertIsDisplayed()
            compose.onNodeWithContentDescription("Close sign details").performClick()
            compose.onNodeWithText("restroom").assertIsDisplayed()
        }

    @Test
    fun `English fallback keeps its spoken locale and is labeled in a Japanese theme`(): Unit =
        runBlocking {
            val app = ApplicationProvider.getApplicationContext<android.content.Context>()
            val source = AssetPackSource(app.assets)
            val loader = PackLoader(source, PackValidator(1, strictLocales = false), Dispatchers.IO)
            val cards =
                DebugDraftContentRepository(PackContentRepository(loader), loader, source)
                    .cards(AppLanguage.EN)
                    .take(1)
                    .map { it.copy(content = it.content.copy(fellBack = true)) }
            compose.setContent {
                HannunTheme(japanese = true) {
                    SignLibraryScreen(LibraryState(cards, loading = false), {}, {}, {}, {}, {}, AudioState(), AppContainer(app).images)
                }
            }
            compose.onNodeWithTag("sign-list").performScrollToNode(hasText("Restroom"))
            val layouts = mutableListOf<TextLayoutResult>()
            compose
                .onNodeWithText("Restroom", useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            val input = layouts.single().layoutInput
            val locale =
                input.text.spanStyles
                    .firstOrNull { it.item.localeList != null }
                    ?.item
                    ?.localeList ?: input.style.localeList
            locale?.get(0)?.language shouldBe "en"
            compose.onNodeWithText("English translation", useUnmergedTree = true).assertIsDisplayed()
        }

    @Test
    fun `load failure offers retry and leaves the guide available for navigation`() {
        var retries = 0
        var backs = 0
        val app = ApplicationProvider.getApplicationContext<android.content.Context>()
        compose.setContent {
            HannunTheme {
                SignLibraryScreen(LibraryState(loading = false, error = true), {
                    retries++
                }, { backs++ }, {}, {}, {}, AudioState(), AppContainer(app).images)
            }
        }
        compose.onNodeWithText("Try again").performClick()
        retries shouldBe 1
        compose.onNodeWithContentDescription("Back to learning").performClick()
        backs shouldBe 1
    }
}
