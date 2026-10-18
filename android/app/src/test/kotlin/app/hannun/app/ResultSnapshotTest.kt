package app.hannun.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import app.hannun.core.designsystem.HannunTheme
import app.hannun.core.domain.model.Rating
import app.hannun.core.domain.model.SessionStatus
import app.hannun.core.domain.rules.SessionRules
import app.hannun.core.domain.usecase.SessionResult
import app.hannun.core.testing.aSession
import app.hannun.core.testing.anEvent
import app.hannun.feature.result.ResultScreen
import app.hannun.feature.result.ResultState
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
class ResultSnapshotTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `result geometry and pixels follow the HTML result reference`() {
        compose.activity.enableEdgeToEdge()
        WindowCompat
            .getInsetsController(
                compose.activity.window,
                compose.activity.window.decorView,
            ).hide(WindowInsetsCompat.Type.systemBars())
        val session = aSession(status = SessionStatus.RESULT_PENDING, undoableEventId = "e3")
        val view =
            SessionRules.view(
                session,
                listOf(anEvent("e1", card = "c1"), anEvent("e2", card = "c2"), anEvent("e3", card = "c3", rating = Rating.AGAIN)),
            )
        compose.setContent { HannunTheme { ResultScreen(ResultState(SessionResult(view, 0, view.missedCardIds)), {}) } }
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        val output = File(requireNotNull(System.getProperty("hannun.snapshotOutput")), "result.png")
        output.parentFile!!.mkdirs()
        output.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val baseline = File(requireNotNull(System.getProperty("hannun.snapshotRoot")), "result.png")
        val geometry =
            listOf("result-count", "result-title").associateWith {
                compose.onNodeWithTag(it).getUnclippedBoundsInRoot().toString()
            }
        File(output.parentFile, "result-geometry.json").writeText(JSONObject(geometry).toString(2))
        if (System.getProperty("hannun.updateSnapshots") == "true") output.copyTo(baseline, overwrite = true)
        check(baseline.isFile) { "Missing reviewed baseline: $baseline" }

        fun compare(file: File): Pair<Double, Double> {
            val expected = requireNotNull(BitmapFactory.decodeFile(file.path))
            expected.width shouldBe bitmap.width
            expected.height shouldBe bitmap.height
            val actualPixels = IntArray(bitmap.width * bitmap.height)
            val expectedPixels = IntArray(actualPixels.size)
            bitmap.getPixels(actualPixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            expected.getPixels(expectedPixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            var changed = 0
            var error = 0L
            actualPixels.indices.forEach { pixel ->
                val differences =
                    listOf(0, 8, 16).map { shift ->
                        abs(
                            (actualPixels[pixel] shr shift and 255) - (expectedPixels[pixel] shr shift and 255),
                        )
                    }
                if (differences.any { it > 8 }) changed++
                error += differences.sum()
            }
            return changed.toDouble() / actualPixels.size to error / (actualPixels.size * 3.0 * 255.0)
        }
        check(compare(baseline).first <= 0.01) { "Native result snapshot differs: $output" }
        val html = File(requireNotNull(System.getProperty("hannun.htmlReference")))
        val mean = compare(File(html, "result.png")).second
        File(output.parentFile, "result-error.txt").writeText("HTML mean RGB error=$mean\n")
        check(mean <= 0.05) { "HTML result mean RGB error exceeds 5%: $mean" }
        val metrics = JSONObject(File(html, "metrics-result.json").readText()).getJSONArray("screens").getJSONObject(0)
        val title = compose.onNodeWithTag("result-title").getUnclippedBoundsInRoot()
        File(output.parentFile, "result-metrics.txt").writeText("title=$title\n")
        check(abs(title.top.value - metrics.getJSONObject("title").getDouble("y")) <= 2.0) { "Result title bounds=$title" }
    }
}
