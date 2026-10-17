package app.hannun.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import app.hannun.core.designsystem.HannunTheme
import app.hannun.core.domain.rules.SessionRules
import app.hannun.core.domain.usecase.HomeSummary
import app.hannun.core.testing.aSession
import app.hannun.feature.home.HomeScreen
import app.hannun.feature.home.HomeState
import io.kotest.matchers.shouldBe
import org.json.JSONObject
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-w360dp-h800dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeSnapshotTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `home first visit caught up empty and resume match reviewed baselines`() {
        compose.activity.enableEdgeToEdge()
        WindowCompat
            .getInsetsController(
                compose.activity.window,
                compose.activity.window.decorView,
            ).hide(WindowInsetsCompat.Type.systemBars())
        val index = mutableIntStateOf(0)
        val summaries =
            listOf(
                HomeSummary(10, 0, 10, 0, 10, null),
                HomeSummary(0, 0, 10, 10, 10, null),
                HomeSummary(0, 0, 0, 0, 0, null),
                HomeSummary(10, 3, 10, 3, 10, SessionRules.view(aSession(), emptyList())),
            )
        compose.setContent { HannunTheme { key(index.intValue) { HomeScreen(HomeState(summary = summaries[index.intValue]), {}, {}) } } }
        summaries.indices.forEach { scene ->
            compose.runOnIdle { index.intValue = scene }
            compose.waitForIdle()
            val actual = compose.onRoot().captureToImage().asAndroidBitmap()
            actual.width shouldBe 360
            actual.height shouldBe 800
            val filename = "home-${scene + 1}.png"
            val output = File(requireNotNull(System.getProperty("hannun.snapshotOutput")), filename)
            requireNotNull(output.parentFile).mkdirs()
            output.outputStream().use { actual.compress(Bitmap.CompressFormat.PNG, 100, it) }
            val baseline = File(requireNotNull(System.getProperty("hannun.snapshotRoot")), filename)
            if (System.getProperty("hannun.updateSnapshots") == "true") output.copyTo(baseline, overwrite = true)
            check(baseline.isFile) { "Missing reviewed baseline: $baseline" }
            val expected = requireNotNull(BitmapFactory.decodeFile(baseline.path))
            val pixels = IntArray(actual.width * actual.height)
            val reference = IntArray(pixels.size)
            actual.getPixels(pixels, 0, actual.width, 0, 0, actual.width, actual.height)
            expected.getPixels(reference, 0, actual.width, 0, 0, actual.width, actual.height)
            val changed =
                pixels.indices.count { p ->
                    listOf(0, 8, 16).any { s ->
                        abs(
                            (pixels[p] shr s and 255) - (reference[p] shr s and 255),
                        ) >
                            8
                    }
                }
            check(changed.toDouble() / pixels.size <= 0.01) { "Native home snapshot differs: $output" }
            if (scene == 0) {
                val htmlRoot = File(requireNotNull(System.getProperty("hannun.htmlReference")))
                val html = requireNotNull(BitmapFactory.decodeFile(File(htmlRoot, "home.png").path))
                html.getPixels(reference, 0, actual.width, 0, 0, actual.width, actual.height)
                val error =
                    pixels.indices
                        .sumOf { p ->
                            listOf(0, 8, 16).sumOf { s ->
                                abs((pixels[p] shr s and 255) - (reference[p] shr s and 255)).toLong()
                            }
                        }.toDouble() /
                        (pixels.size * 3.0 * 255.0)
                check(error <= 0.05) { "Home HTML mean RGB error exceeds 5%: $error" }
                val metrics = JSONObject(File(htmlRoot, "metrics-home.json").readText()).getJSONArray("screens").getJSONObject(0)
                val photo = compose.onNodeWithContentDescription("A Korean station exit sign").getUnclippedBoundsInRoot()
                val button = compose.onNodeWithText("Start learning").getUnclippedBoundsInRoot()
                check(abs(photo.top.value - metrics.getJSONObject("photo").getDouble("y")) <= 8.0) { "Home photo top=$photo" }
                check(abs(button.top.value - metrics.getJSONObject("button").getDouble("y")) <= 8.0) { "Home button top=$button" }
            }
        }
    }
}
