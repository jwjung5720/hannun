package app.hannun.app

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import app.hannun.core.domain.model.ReportDraft
import app.hannun.core.domain.port.ReportActions

class AndroidReportActions(
    context: Context,
) : ReportActions {
    private val app = context.applicationContext

    override fun openEmail(draft: ReportDraft): Boolean {
        val intent = emailReportIntent(draft)
        if (intent.resolveActivity(app.packageManager) == null) return false
        return try {
            app.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    override fun copyDetails(text: String): Boolean {
        val clipboard = app.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
        return try {
            clipboard.setPrimaryClip(ClipData.newPlainText(app.getString(R.string.report_clip_label), text))
            true
        } catch (_: SecurityException) {
            false
        }
    }
}

internal fun emailReportIntent(draft: ReportDraft): Intent {
    val uri =
        Uri.parse(
            "mailto:${Uri.encode(draft.recipient, "@")}?subject=${Uri.encode(draft.subject)}&body=${Uri.encode(draft.body)}",
        )
    return Intent(Intent.ACTION_SENDTO, uri)
        .putExtra(Intent.EXTRA_SUBJECT, draft.subject)
        .putExtra(Intent.EXTRA_TEXT, draft.body)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}
