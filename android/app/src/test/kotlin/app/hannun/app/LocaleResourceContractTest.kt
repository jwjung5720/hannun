package app.hannun.app

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import androidx.test.core.app.ApplicationProvider
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LocaleResourceContractTest {
    private fun resources(tag: String): android.content.res.Resources {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val configuration = Configuration(context.resources.configuration).apply { setLocales(LocaleList.forLanguageTags(tag)) }
        return context.createConfigurationContext(configuration).resources
    }

    @Test
    fun `L10N-16 English quantities and Japanese counters use the actual platform plural resources`() {
        val count = app.hannun.feature.home.R.plurals.home_sign_count
        resources("en").getQuantityString(count, 1, 1) shouldBe "1 sign"
        resources("en").getQuantityString(count, 10, 10) shouldBe "10 signs"
        resources("ja").getQuantityString(count, 1, 1) shouldBe "1枚"
        resources("ja").getQuantityString(count, 10, 10) shouldBe "10枚"
    }

    @Test
    fun `L10N-18 British English inherits the base copy when no regional override is defined`() {
        val title = app.hannun.feature.home.R.string.home_title
        resources("en-GB").getString(title) shouldBe resources("en").getString(title)
        resources("en-GB").getString(title) shouldBe "Find your way."
    }
}
