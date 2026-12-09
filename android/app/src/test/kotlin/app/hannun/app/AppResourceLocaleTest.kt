package app.hannun.app

import androidx.test.core.app.ApplicationProvider
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32, 33], qualifiers = "ko-w360dp-h800dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppResourceLocaleTest {
    @Test
    fun `unsupported system language renders English quantities without changing platform language choice`() {
        val platform = SystemAppLanguagePlatform(ApplicationProvider.getApplicationContext())
        val original = platform.currentTag()
        Robolectric.buildActivity(MainActivity::class.java).setup().use { controller ->
            val resources = controller.get().resources
            resources.getQuantityString(app.hannun.feature.home.R.plurals.library_count, 1, 1) shouldBe "1 sign · available offline"
            resources.getQuantityString(app.hannun.feature.home.R.plurals.home_sign_count, 1, 1) shouldBe "1 sign"
            resources.getQuantityString(app.hannun.feature.result.R.plurals.result_explored, 1, 1) shouldBe "You explored 1 sign."
            resources.getQuantityString(app.hannun.feature.result.R.plurals.result_revisit, 1, 1) shouldBe "1 sign to revisit tomorrow."
            resources.getQuantityString(app.hannun.feature.result.R.plurals.result_explored, 2, 2) shouldBe "You explored 2 signs."
            platform.currentTag() shouldBe original
        }
    }

    @Test
    @Config(qualifiers = "ja-w360dp-h800dp-mdpi")
    fun `system Japanese keeps Japanese counters`() {
        Robolectric.buildActivity(MainActivity::class.java).setup().use { controller ->
            controller.get().resources.getQuantityString(app.hannun.feature.home.R.plurals.home_sign_count, 1, 1) shouldBe "1枚"
        }
    }

    @Test
    @Config(qualifiers = "en-rGB-w360dp-h800dp-mdpi")
    fun `supported regional English keeps its resource locale`() {
        Robolectric.buildActivity(MainActivity::class.java).setup().use { controller ->
            controller
                .get()
                .resources.configuration.locales[0]
                .toLanguageTag() shouldBe "en-GB"
        }
    }

    @Test
    @Config(qualifiers = "ar-rXB-w360dp-h800dp-mdpi")
    fun `RTL pseudolocale remains available for layout regression checks`() {
        Robolectric.buildActivity(MainActivity::class.java).setup().use { controller ->
            controller
                .get()
                .resources.configuration.locales[0]
                .toLanguageTag() shouldBe "ar-XB"
        }
    }
}
