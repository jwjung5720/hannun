package app.hannun.feature.learn

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.hannun.core.designsystem.HannunButton
import app.hannun.core.designsystem.HannunTextButton
import app.hannun.core.designsystem.LocalHannunPalette
import app.hannun.core.domain.model.ReportDraft
import app.hannun.core.domain.port.ReportActions

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReportSheet(
    card: CardUi,
    context: ReportContext,
    actions: ReportActions?,
    onDismiss: () -> Unit,
) {
    var selected by rememberSaveable(card.id.value) { mutableStateOf<String?>(null) }
    var noEmail by remember { mutableStateOf(false) }
    var copyFallback by remember { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }
    val issue = ReportIssue.entries.firstOrNull { it.name == selected }
    val email = context.supportEmail?.trim()?.takeIf { it.isNotEmpty() }
    val palette = LocalHannunPalette.current
    val reference = stringResource(R.string.report_reference, card.id.value, card.revision)
    val issueLine = issue?.let { stringResource(R.string.report_issue_line, stringResource(issueLabel(it))) }
    val body =
        listOfNotNull(
            stringResource(R.string.report_body_title),
            reference,
            context.packVersion?.let { stringResource(R.string.report_pack_line, it) },
            context.appVersion?.let { stringResource(R.string.report_app_line, it) },
            context.language?.let { stringResource(R.string.report_language_line, it) },
            issueLine,
            email?.let { stringResource(R.string.report_contact_line, it) },
        ).joinToString("\n")
    val subject = stringResource(R.string.report_subject, card.id.value)
    ModalBottomSheet(
        onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = palette.surface,
        contentColor = palette.onSurface,
    ) {
        app.hannun.core.designsystem
            .HannunImmersiveDialog()
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(if (email == null) R.string.report_copy_title else R.string.report_title),
                style = MaterialTheme.typography.headlineLarge,
            )
            Text(stringResource(if (email == null) R.string.report_intro_copy else R.string.report_intro_email), color = palette.muted)
            ReportIssue.entries.forEach { option ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(
                        selected = option == issue,
                        onClick = {
                            selected = option.name
                            copied = false
                        },
                        role = Role.RadioButton,
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(option == issue, null)
                    Text(stringResource(issueLabel(option)), Modifier.padding(start = 8.dp))
                }
            }
            Text(reference, style = MaterialTheme.typography.bodySmall, color = palette.muted)
            if (noEmail) {
                Text(stringResource(R.string.report_no_email), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
            if (copyFallback) Text(stringResource(R.string.report_copy_fallback))
            if (noEmail || copyFallback) SelectionContainer { Text(body) }
            if (copied) Text(stringResource(R.string.report_copied), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            if (email != null) {
                HannunButton(
                    stringResource(R.string.report_email),
                    {
                        if (actions?.openEmail(ReportDraft(email, subject, body)) == true) onDismiss() else noEmail = true
                    },
                    Modifier.fillMaxWidth(),
                    enabled = issue != null,
                )
            }
            val copyLabel = stringResource(R.string.report_copy)
            val copy = {
                copied = actions?.copyDetails(body) == true
                copyFallback = !copied
            }
            if (email == null) {
                HannunButton(copyLabel, copy, Modifier.fillMaxWidth(), enabled = issue != null)
            } else {
                HannunTextButton(copyLabel, copy, Modifier.fillMaxWidth(), enabled = issue != null)
            }
            HannunTextButton(stringResource(R.string.report_cancel), onDismiss, Modifier.fillMaxWidth())
        }
    }
}

private fun issueLabel(issue: ReportIssue): Int =
    when (issue) {
        ReportIssue.MEANING -> R.string.report_meaning
        ReportIssue.KOREAN_TEXT -> R.string.report_korean
        ReportIssue.AUDIO -> R.string.report_audio
        ReportIssue.PHOTO -> R.string.report_photo
        ReportIssue.OTHER -> R.string.report_other
    }
