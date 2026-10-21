package app.hannun.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.hannun.core.designsystem.HannunTextButton
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.ReportDraft
import app.hannun.core.domain.port.ReportActions

@Composable
fun ContactDialog(
    appVersion: String,
    packVersion: String?,
    language: AppLanguage,
    email: String?,
    actions: ReportActions,
    onClose: () -> Unit,
) {
    val recipient = email?.trim()?.takeIf { it.isNotEmpty() }
    val subject = stringResource(R.string.contact_subject)
    val body =
        listOfNotNull(
            stringResource(R.string.contact_app_line, appVersion),
            packVersion?.let { stringResource(R.string.contact_pack_line, it) },
            stringResource(R.string.contact_language_line, language.tag),
            recipient?.let { stringResource(R.string.contact_address_line, it) },
        ).joinToString("\n")
    var status by remember { mutableStateOf<Int?>(null) }
    AlertDialog(onDismissRequest = onClose, title = {
        app.hannun.core.designsystem
            .HannunImmersiveDialog()
        Text(stringResource(R.string.settings_contact))
    }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(if (recipient == null) R.string.contact_no_address else R.string.contact_email_hint))
            SelectionContainer { Text(body) }
            status?.let { Text(stringResource(it), Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
            if (recipient != null) {
                HannunTextButton(stringResource(R.string.contact_email), {
                    if (actions.openEmail(ReportDraft(recipient, subject, body))) onClose() else status = R.string.contact_no_email
                })
            }
            HannunTextButton(stringResource(R.string.contact_copy), {
                status = if (actions.copyDetails(body)) R.string.contact_copied else R.string.contact_copy_failed
            })
        }
    }, confirmButton = { HannunTextButton(stringResource(R.string.contact_close), onClose) })
}
