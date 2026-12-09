package app.hannun.app

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.printToString
import app.hannun.core.designsystem.HannunTheme
import io.kotest.matchers.shouldBe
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
class GalleryNavigationTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun `cancelled passport photo remains browsable and deletable without published cards`() {
        val root = AppContainer(compose.activity)
        val input = File(compose.activity.cacheDir, "sign.webp")
        compose.activity.assets
            .open("content/base/images/exit.webp")
            .use { source -> input.outputStream().use { source.copyTo(it) } }
        val name =
            runBlocking {
                root.settings.update { it.copy(onboarded = true) }
                val photo = root.discoveries.importPhoto(Uri.fromFile(input).toString()).valueOrNull()!!
                root.discoveries.discardPhoto(photo)
                root.gallery
                    .list()
                    .valueOrNull()!!
                    .size shouldBe 1
                photo
            }
        compose.setContent { HannunTheme { HannunApp(root) } }
        click("Photos", scroll = false)
        compose.waitUntil(15_000) { compose.onAllNodes(hasText("My sign photos")).fetchSemanticsNodes().isNotEmpty() }
        waitForImage(name)
        capture("grid")
        compose.onNodeWithTag("gallery-photo-$name").performScrollTo().performClick()
        waitForImage(name)
        capture("detail")
        click("Enlarge photo")
        compose.onNodeWithTag("gallery-zoom").assertExists()
        waitForImage(name)
        capture("zoom")
        compose.onNodeWithContentDescription("Back").performClick()
        click("Delete photo")
        click("Delete", scroll = false)
        compose.waitUntil(15_000) {
            compose.onAllNodes(hasText("Take a photo") and hasClickAction() and isEnabled()).fetchSemanticsNodes().isNotEmpty()
        }
        runBlocking { root.gallery.list().valueOrNull()!! } shouldBe emptyList()
        root.galleryPhotos.file(name) shouldBe null
    }

    @Test fun `returning to a saved gallery refreshes photos captured elsewhere`() {
        val root = AppContainer(compose.activity)
        runBlocking { root.settings.update { it.copy(onboarded = true) } }
        compose.setContent { HannunTheme { HannunApp(root) } }
        click("Photos", scroll = false)
        compose.waitUntil(15_000) { compose.onAllNodes(hasText("No photos yet")).fetchSemanticsNodes().isNotEmpty() }
        click("Learn", scroll = false)
        val input = File(compose.activity.cacheDir, "second.webp")
        compose.activity.assets
            .open("content/base/images/exit.webp")
            .use { source -> input.outputStream().use { source.copyTo(it) } }
        val name = runBlocking { root.discoveries.importPhoto(Uri.fromFile(input).toString()).valueOrNull()!! }
        click("Photos", scroll = false)
        compose.waitUntil(15_000) {
            compose
                .onAllNodes(
                    androidx.compose.ui.test
                        .hasTestTag("gallery-photo-$name"),
                ).fetchSemanticsNodes()
                .isNotEmpty()
        }
    }

    private fun waitForImage(name: String) {
        try {
            compose.waitUntil(15_000) {
                compose
                    .onAllNodes(
                        androidx.compose.ui.test
                            .hasTestTag("gallery-loaded-$name"),
                        useUnmergedTree = true,
                    ).fetchSemanticsNodes()
                    .isNotEmpty()
            }
        } catch (failure: androidx.compose.ui.test.ComposeTimeoutException) {
            capture("failure")
            throw AssertionError("Photo did not load: ${compose.onRoot(useUnmergedTree = true).printToString()}", failure)
        }
    }

    private fun capture(name: String) {
        val directory = File(System.getProperty("hannun.snapshotOutput"), "gallery-review").apply { mkdirs() }
        File(directory, "$name.png").outputStream().use {
            compose
                .onRoot()
                .captureToImage()
                .asAndroidBitmap()
                .compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    private fun click(
        text: String,
        scroll: Boolean = true,
    ) {
        compose.waitUntil(
            15_000,
        ) { compose.onAllNodes(hasText(text) and hasClickAction() and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        val node = compose.onNode(hasText(text) and hasClickAction() and isEnabled())
        if (scroll) node.performScrollTo()
        node.performClick()
    }
}
