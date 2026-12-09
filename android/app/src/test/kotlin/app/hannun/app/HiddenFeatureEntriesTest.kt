package app.hannun.app

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToString
import androidx.test.core.app.ApplicationProvider
import app.hannun.core.designsystem.HannunTheme
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Sign challenges and the sign passport are paused: no entry point or copy may point users to them. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-w360dp-h800dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HiddenFeatureEntriesTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `home hides challenges and passport even when their content is available`() {
        val source =
            app.hannun.core.data.content
                .AssetPackSource(compose.activity.assets)
        val root =
            AppContainer(
                compose.activity,
                clock =
                    app.hannun.core.testing
                        .FakeClock(),
                contentDecorator = { production ->
                    DebugDraftContentRepository(
                        production,
                        app.hannun.core.data.content.PackLoader(
                            source,
                            app.hannun.core.data.content
                                .PackValidator(BuildConfig.VERSION_CODE, strictLocales = false),
                            kotlinx.coroutines.Dispatchers.IO,
                        ),
                        source,
                    )
                },
            )
        runBlocking { root.settings.update { it.copy(onboarded = true) } }
        compose.setContent { HannunTheme { HannunApp(root) } }
        // Glance training needs the same installed cards as the passport, so it proves the content loaded.
        waitFor("Glance training")
        waitFor("Photo gallery")
        compose.waitForIdle()
        val tree = compose.onRoot(useUnmergedTree = true).printToString()
        tree.contains("Sign challenges") shouldBe false
        tree.contains("My sign passport") shouldBe false
    }

    @Test
    fun `gallery and privacy copy no longer mention the passport`() {
        for (tag in listOf("en", "ja")) {
            val context = localized(tag)
            val copy =
                listOf(
                    app.hannun.feature.gallery.R.string.gallery_intro,
                    app.hannun.feature.gallery.R.string.gallery_delete_body,
                    app.hannun.feature.settings.R.string.privacy_passport_title,
                    app.hannun.feature.settings.R.string.privacy_passport_body,
                    app.hannun.feature.settings.R.string.privacy_analytics_body,
                ).joinToString("\n") { context.getString(it) }
            copy shouldNotContain "passport"
            copy shouldNotContain "パスポート"
        }
    }

    private fun localized(tag: String): Context {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val configuration = Configuration(context.resources.configuration).apply { setLocales(LocaleList.forLanguageTags(tag)) }
        return context.createConfigurationContext(configuration)
    }

    private fun waitFor(text: String) {
        try {
            compose.waitUntil(timeoutMillis = 15_000) {
                compose.onAllNodes(hasText(text), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
            }
        } catch (failure: androidx.compose.ui.test.ComposeTimeoutException) {
            throw AssertionError("Waiting for '$text': ${compose.onRoot().printToString()}", failure)
        }
    }
}
