package app.hannun.app

import android.app.LocaleManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SystemAppLanguagePlatformTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `L10N-14 Android 13 and later use the system app language facility`() {
        val platform = SystemAppLanguagePlatform(context)
        try {
            platform.apply("ja")
            context.getSystemService(LocaleManager::class.java).applicationLocales.toLanguageTags() shouldBe "ja"
            platform.currentTag() shouldBe "ja"
        } finally {
            platform.apply("")
        }
    }

    @Test
    @Config(sdk = [32])
    fun `L10N-14 Android 12 uses the AppCompat locale delegate`() {
        val platform = SystemAppLanguagePlatform(context)
        try {
            platform.apply("ja")
            androidx.appcompat.app.AppCompatDelegate
                .getApplicationLocales()
                .toLanguageTags() shouldBe "ja"
            platform.currentTag() shouldBe "ja"
        } finally {
            platform.apply("")
        }
    }

    @Test
    fun `L10N-15 system settings advertise exactly the supported app languages`() {
        val tags = mutableListOf<String>()
        context.resources.getXml(R.xml.locale_config).use { parser ->
            while (parser.next() != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
                if (parser.eventType == org.xmlpull.v1.XmlPullParser.START_TAG && parser.name == "locale") {
                    tags += parser.getAttributeValue("http://schemas.android.com/apk/res/android", "name")
                }
            }
        }
        tags shouldBe listOf("en", "ja")
    }
}
