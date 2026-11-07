package app.hannun.app

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import androidx.test.core.app.ApplicationProvider
import io.kotest.matchers.string.shouldContain
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PrivacyBackupCopyTest {
    private fun copy(tag: String): String {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val configuration = Configuration(context.resources.configuration).apply { setLocales(LocaleList.forLanguageTags(tag)) }
        return context.createConfigurationContext(configuration).getString(app.hannun.feature.settings.R.string.privacy_passport_body)
    }

    @Test
    fun `English distinguishes backed up records and recognized text from excluded photo files`() {
        val body = copy("en")
        body shouldContain "Records, notes and recognized text may follow your device’s backup settings."
        body shouldContain "Photo files are excluded from backups."
    }

    @Test
    fun `Japanese distinguishes backed up records and recognized text from excluded photo files`() {
        val body = copy("ja")
        body shouldContain "記録・メモ・読み取った文字は、端末の設定に応じてバックアップされる場合があります。"
        body shouldContain "写真ファイルはバックアップに含まれません。"
    }
}
