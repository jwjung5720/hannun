package app.hannun.app

import android.content.res.Configuration
import android.os.LocaleList
import app.hannun.core.domain.model.AppLanguage
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class UiLanguageTest {
    @Test
    fun `Android locale list selects the first supported language for typography`() {
        val configuration = Configuration()
        configuration.setLocales(LocaleList(Locale.FRENCH, Locale.JAPANESE))
        configuration.resolveAppLanguage() shouldBe AppLanguage.JA
        configuration.setLocales(LocaleList(Locale.FRENCH, Locale.UK, Locale.JAPANESE))
        configuration.resolveAppLanguage() shouldBe AppLanguage.EN
        configuration.setLocales(LocaleList.getEmptyLocaleList())
        configuration.resolveAppLanguage() shouldBe AppLanguage.EN
        configuration.setLocales(LocaleList(Locale.JAPANESE))
        configuration.resolveAppLanguage(AppLanguage.EN) shouldBe AppLanguage.EN
    }
}
