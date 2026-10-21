package app.hannun.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import app.hannun.core.designsystem.HannunKorean
import app.hannun.core.designsystem.HannunTheme
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.Category
import app.hannun.core.domain.model.FocusRegion
import app.hannun.core.domain.rules.SessionRules
import app.hannun.core.testing.aSession
import app.hannun.feature.learn.CardUi
import app.hannun.feature.learn.LearnIntent
import app.hannun.feature.learn.LearnReducer
import app.hannun.feature.learn.LearnScreen
import coil3.ImageLoader
import io.kotest.matchers.shouldBe
import org.json.JSONObject
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-w360dp-h800dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LearnSnapshotTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `UI-30 initial card uses Korean font and locale and matches the HTML reference`() {
        compose.activity.enableEdgeToEdge()
        WindowCompat
            .getInsetsController(
                compose.activity.window,
                compose.activity.window.decorView,
            ).hide(WindowInsetsCompat.Type.systemBars())
        val rows =
            JSONObject(
                compose.activity.assets
                    .open("content/base/cards.json")
                    .bufferedReader()
                    .use { it.readText() },
            ).getJSONArray("cards")
        // Renderer-only fixtures: no draft is published or written to the real repository.
        val cards =
            (0 until rows.length()).map { index ->
                val row = rows.getJSONObject(index)
                val focus = row.getJSONArray("focus")
                CardUi(
                    CardId(row.getString("id")),
                    Category.valueOf(row.getString("category")),
                    row.getString("korean_text"),
                    "unused answer",
                    row.getString("image"),
                    row.getString("audio"),
                    focus = FocusRegion(focus.getDouble(0), focus.getDouble(1), focus.getDouble(2), focus.getDouble(3)),
                )
            }
        val state = LearnReducer(cards).initial(SessionRules.view(aSession(cardIds = cards.map { it.id.value }), emptyList())).state
        val loaded = AtomicBoolean(false)
        val loader = ImageLoader.Builder(compose.activity).build()
        compose.setContent {
            HannunTheme {
                LearnScreen(
                    state,
                    { if (it is LearnIntent.ImageLoaded) loaded.set(true) },
                    loader,
                    { "file:///android_asset/content/base/$it" },
                )
            }
        }
        compose.waitUntil(15_000) { loaded.get() }
        compose.waitForIdle()
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText("화장실", useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        layouts
            .single()
            .layoutInput.style.fontFamily shouldBe HannunKorean
        layouts
            .single()
            .layoutInput.style.localeList
            ?.get(0)
            ?.language shouldBe "ko"
        val actual = compose.onRoot().captureToImage().asAndroidBitmap()
        val filename = "learn.png"
        val output = File(requireNotNull(System.getProperty("hannun.snapshotOutput")), filename)
        requireNotNull(output.parentFile).mkdirs()
        output.outputStream().use { actual.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val photo = compose.onNodeWithTag("learn-photo", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val known = compose.onNodeWithText("Got it").getUnclippedBoundsInRoot()
        val korean = compose.onNodeWithText("화장실", useUnmergedTree = true).getUnclippedBoundsInRoot()
        File(requireNotNull(output.parentFile), "learn-metrics.json").writeText(
            JSONObject()
                .put("photo", photo.toString())
                .put("known", known.toString())
                .put("korean", korean.toString())
                .toString(2),
        )
        val baseline = File(requireNotNull(System.getProperty("hannun.snapshotRoot")), filename)
        if (System.getProperty("hannun.updateSnapshots") == "true") output.copyTo(baseline, overwrite = true)
        check(baseline.isFile) { "Missing reviewed baseline: $baseline" }
        val pixels = IntArray(actual.width * actual.height)
        actual.getPixels(pixels, 0, actual.width, 0, 0, actual.width, actual.height)

        fun compare(bitmap: Bitmap): Pair<Double, Double> {
            bitmap.width shouldBe actual.width
            bitmap.height shouldBe actual.height
            val expected = IntArray(pixels.size)
            bitmap.getPixels(expected, 0, actual.width, 0, 0, actual.width, actual.height)
            val changed =
                pixels.indices.count { p ->
                    listOf(0, 8, 16).any { s ->
                        abs(
                            (pixels[p] shr s and 255) - (expected[p] shr s and 255),
                        ) >
                            8
                    }
                }
            val mean =
                pixels.indices
                    .sumOf { p ->
                        listOf(0, 8, 16).sumOf { s ->
                            abs((pixels[p] shr s and 255) - (expected[p] shr s and 255)).toLong()
                        }
                    }.toDouble() /
                    (pixels.size * 3.0 * 255.0)
            return changed.toDouble() / pixels.size to mean
        }
        check(
            compare(requireNotNull(BitmapFactory.decodeFile(baseline.path))).first <= 0.01,
        ) { "Native learning snapshot differs: $output" }
        // ADR-34: keep native pixels, Korean font/locale and usable photo/rating geometry.
        check(photo.right.value > photo.left.value && photo.bottom.value > photo.top.value)
        check(known.bottom.value <= 800f) { "Rating action escaped the visible screen" }
        loader.shutdown()
    }
}
