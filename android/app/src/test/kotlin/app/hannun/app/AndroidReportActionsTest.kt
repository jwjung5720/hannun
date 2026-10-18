package app.hannun.app

import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import app.hannun.core.domain.model.ReportDraft
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AndroidReportActionsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val draft = ReportDraft("help+test@example.invalid", "한눈 & details?", "Card: a\n문제: photo #1")

    @Test
    fun `email drafting uses mailto and preserves Unicode plus signs and reserved characters`() {
        val intent = emailReportIntent(draft)
        intent.action shouldBe Intent.ACTION_SENDTO
        val encoded = intent.data!!.encodedSchemeSpecificPart
        Uri.decode(encoded.substringBefore('?')) shouldBe draft.recipient
        val parameters =
            encoded.substringAfter('?').split('&').associate {
                it.substringBefore('=') to Uri.decode(it.substringAfter('='))
            }
        parameters["subject"] shouldBe draft.subject
        parameters["body"] shouldBe draft.body
        intent.getStringExtra(Intent.EXTRA_SUBJECT) shouldBe draft.subject
        intent.getStringExtra(Intent.EXTRA_TEXT) shouldBe draft.body
        (intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0) shouldBe true
    }

    @Test
    fun `no installed email handler returns false without starting an activity`() {
        AndroidReportActions(context).openEmail(draft) shouldBe false
        shadowOf(context as android.app.Application).nextStartedActivity shouldBe null
    }

    @Test
    fun `an available email handler opens an editable draft rather than sending anything`() {
        val intent = emailReportIntent(draft)
        val component = ComponentName("example.mail", "example.mail.ComposeActivity")
        val packages = shadowOf(context.packageManager)
        packages.addActivityIfNotPresent(component).exported = true
        packages.addIntentFilterForActivity(
            component,
            IntentFilter(Intent.ACTION_SENDTO).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                addDataScheme("mailto")
            },
        )
        AndroidReportActions(context).openEmail(draft) shouldBe true
        shadowOf(context as android.app.Application).nextStartedActivity.data shouldBe intent.data
    }

    @Test
    fun `copying a reference preserves every line in the system clipboard`() {
        AndroidReportActions(context).copyDetails(draft.body) shouldBe true
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.primaryClip!!
            .getItemAt(0)
            .text
            .toString() shouldBe draft.body
    }
}
