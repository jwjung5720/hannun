package app.hannun.feature.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hannun.core.designsystem.HannunArrow
import app.hannun.core.designsystem.HannunSpacing
import app.hannun.core.designsystem.HannunTextButton
import app.hannun.core.designsystem.LocalHannunPalette
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.ContentUpdateFailure
import app.hannun.core.domain.model.ContentUpdateState

@Composable
fun SettingsScreen(
    state: SettingsState,
    onIntent: (SettingsIntent) -> Unit,
    appVersion: String,
    onBack: () -> Unit,
    onIntroduction: () -> Unit,
    onPrivacy: () -> Unit,
    onContact: () -> Unit,
    language: AppLanguage = AppLanguage.EN,
    tools: @Composable () -> Unit = {},
) {
    val colors = LocalHannunPalette.current
    val enabled = !state.loading && !state.busy && !state.confirmReset && !state.chooseLanguage && state.settings != null
    BackHandler {
        if (state.confirmReset) {
            onIntent(SettingsIntent.CancelReset)
        } else if (state.chooseLanguage) {
            onIntent(SettingsIntent.CancelLanguage)
        } else if (!state.busy) {
            onBack()
        }
    }
    Box(Modifier.fillMaxSize().background(colors.background), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = HannunSpacing.MaximumWidth).fillMaxSize()) {
            SettingsHeader(stringResource(R.string.settings_title), onBack, !state.busy)
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                if (state.loading || state.busy) CircularProgressIndicator(Modifier.size(24.dp))
                if (state.error != null) {
                    Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                        Text(
                            stringResource(
                                when (state.error) {
                                    SettingsError.RESET -> R.string.settings_reset_error
                                    SettingsError.PREFERENCES -> R.string.settings_preferences_error
                                    SettingsError.CONTENT -> R.string.settings_content_error
                                },
                            ),
                            color = colors.error,
                        )
                        HannunTextButton(stringResource(R.string.settings_retry), { onIntent(SettingsIntent.Retry) }, enabled = !state.busy)
                    }
                }
                if (state.notice == SettingsNotice.RESET_DONE) {
                    Text(
                        stringResource(R.string.settings_reset_done),
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        color = colors.secondary,
                    )
                }
                SettingsGroup(stringResource(R.string.settings_learning)) {
                    SettingsRow(
                        stringResource(R.string.settings_language),
                        enabled = enabled,
                        onClick = { onIntent(SettingsIntent.RequestLanguage) },
                        value =
                            stringResource(
                                if (language ==
                                    AppLanguage.JA
                                ) {
                                    R.string.settings_language_ja
                                } else {
                                    R.string.settings_language_en
                                },
                            ),
                    )
                    SettingsDivider()
                    SettingsRow(stringResource(R.string.settings_introduction), enabled = enabled, onClick = onIntroduction)
                    if (language == AppLanguage.JA) {
                        SettingsDivider()
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .toggleable(
                                    state.settings?.showJapaneseReading != false,
                                    enabled = enabled,
                                    role = Role.Switch,
                                    onValueChange = { onIntent(SettingsIntent.JapaneseReading(it)) },
                                ).padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.settings_reading), style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    stringResource(R.string.settings_reading_detail),
                                    color = colors.muted,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            Switch(state.settings?.showJapaneseReading != false, null, enabled = enabled)
                        }
                    }
                }
                SettingsGroup(stringResource(R.string.settings_privacy)) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .toggleable(
                                state.settings?.analyticsConsent == true,
                                enabled = enabled,
                                role = Role.Switch,
                                onValueChange = { onIntent(SettingsIntent.Consent(it)) },
                            ).padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.settings_analytics), style = MaterialTheme.typography.bodyMedium)
                            Text(
                                stringResource(R.string.settings_analytics_detail),
                                color = colors.muted,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Switch(state.settings?.analyticsConsent == true, null, enabled = enabled)
                    }
                    SettingsDivider()
                    SettingsRow(stringResource(R.string.settings_privacy_information), enabled = enabled, onClick = onPrivacy)
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingsGroup(stringResource(R.string.settings_progress)) {
                        SettingsRow(
                            stringResource(R.string.settings_reset),
                            enabled = enabled,
                            danger = true,
                            onClick = { onIntent(SettingsIntent.RequestReset) },
                        )
                    }
                    Text(
                        stringResource(R.string.settings_progress_detail),
                        color = colors.muted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                SettingsGroup(stringResource(R.string.settings_content)) {
                    SettingsRow(
                        stringResource(R.string.settings_signs),
                        detail = state.publishedCount?.let { pluralStringResource(R.plurals.settings_sign_count, it, it) },
                        value = state.packVersion ?: stringResource(R.string.settings_content_pending),
                    )
                    SettingsDivider()
                    SettingsRow(stringResource(R.string.settings_offline), stringResource(R.string.settings_offline_detail))
                    SettingsDivider()
                    ContentUpdatePanel(state.update, enabled) { onIntent(SettingsIntent.CheckUpdates) }
                }
                SettingsGroup(stringResource(R.string.settings_help)) {
                    SettingsRow(stringResource(R.string.settings_contact), enabled = enabled, onClick = onContact)
                    SettingsDivider()
                    SettingsRow(stringResource(R.string.settings_app), value = appVersion)
                }
                tools()
            }
        }
    }
    if (state.confirmReset) {
        AlertDialog(
            onDismissRequest = { onIntent(SettingsIntent.CancelReset) },
            title = { Text(stringResource(R.string.settings_reset_title)) },
            text = { Text(stringResource(R.string.settings_reset_body)) },
            confirmButton = {
                HannunTextButton(
                    stringResource(R.string.settings_reset_confirm),
                    { onIntent(SettingsIntent.ConfirmReset) },
                )
            },
            dismissButton = { HannunTextButton(stringResource(R.string.settings_cancel), { onIntent(SettingsIntent.CancelReset) }) },
        )
    }
    if (state.chooseLanguage) {
        AlertDialog(
            onDismissRequest = { onIntent(SettingsIntent.CancelLanguage) },
            title = { Text(stringResource(R.string.settings_language)) },
            text = {
                Column {
                    AppLanguage.entries.forEach { choice ->
                        SettingsRow(
                            stringResource(if (choice == AppLanguage.JA) R.string.settings_language_ja else R.string.settings_language_en),
                            enabled = !state.busy,
                            onClick = { onIntent(SettingsIntent.ChooseLanguage(choice)) },
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = { HannunTextButton(stringResource(R.string.settings_cancel), { onIntent(SettingsIntent.CancelLanguage) }) },
        )
    }
}

@Composable
private fun ContentUpdatePanel(
    state: ContentUpdateState,
    enabled: Boolean,
    check: () -> Unit,
) {
    val active = state == ContentUpdateState.Checking || state is ContentUpdateState.Downloading || state == ContentUpdateState.Preparing
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val message =
            when (state) {
                ContentUpdateState.Idle -> null
                ContentUpdateState.Checking -> stringResource(R.string.settings_update_checking)
                is ContentUpdateState.Downloading -> stringResource(R.string.settings_update_downloading, state.percent)
                ContentUpdateState.Preparing -> stringResource(R.string.settings_update_preparing)
                is ContentUpdateState.Updated -> stringResource(R.string.settings_update_done)
                ContentUpdateState.Current -> stringResource(R.string.settings_update_current)
                is ContentUpdateState.Failed ->
                    stringResource(
                        when (state.reason) {
                            ContentUpdateFailure.UNAVAILABLE -> R.string.settings_update_unavailable
                            ContentUpdateFailure.NETWORK -> R.string.settings_update_network
                            ContentUpdateFailure.STORAGE -> R.string.settings_update_storage
                            ContentUpdateFailure.APP_UPDATE_REQUIRED -> R.string.settings_update_app_required
                            ContentUpdateFailure.INVALID_CONTENT -> R.string.settings_update_invalid
                        },
                    )
            }
        if (message !=
            null
        ) {
            Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodySmall)
        }
        if (active) CircularProgressIndicator(Modifier.size(24.dp))
        HannunTextButton(
            stringResource(if (state is ContentUpdateState.Failed) R.string.settings_update_retry else R.string.settings_update_check),
            check,
            enabled =
                enabled && !active,
        )
    }
}

@Composable
internal fun SettingsHeader(
    title: String,
    onBack: () -> Unit,
    enabled: Boolean = true,
) {
    val label = stringResource(R.string.settings_back)
    Row(
        Modifier.fillMaxWidth().heightIn(min = HannunSpacing.Header).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        IconButton(onBack, Modifier.size(48.dp).semantics { contentDescription = label }, enabled) { HannunArrow(back = true) }
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Spacer(Modifier.size(48.dp))
    }
}

@Composable
internal fun SettingsGroup(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalHannunPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            title,
            color = colors.muted,
            style =
                MaterialTheme.typography.labelSmall.copy(
                    letterSpacing =
                        if (MaterialTheme.typography.bodyMedium.localeList
                                ?.get(0)
                                ?.language ==
                            "ja"
                        ) {
                            0.sp
                        } else {
                            1.5.sp
                        },
                ),
        )
        Surface(shape = RoundedCornerShape(24.dp), color = colors.surface, border = BorderStroke(1.dp, colors.border)) {
            Column(Modifier.fillMaxWidth(), content = content)
        }
    }
}

@Composable
internal fun SettingsDivider() {
    HorizontalDivider(color = LocalHannunPalette.current.border)
}

@Composable
internal fun SettingsRow(
    title: String,
    detail: String? = null,
    value: String? = null,
    enabled: Boolean = true,
    danger: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val colors = LocalHannunPalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .then(
                if (onClick !=
                    null
                ) {
                    Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                },
            ).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = if (danger) colors.error else colors.onSurface, style = MaterialTheme.typography.bodyMedium)
            detail?.let { Text(it, Modifier.padding(top = 4.dp), color = colors.muted, style = MaterialTheme.typography.bodySmall) }
        }
        value?.let { Text(it, style = MaterialTheme.typography.labelMedium) }
        if (onClick != null) HannunArrow(Modifier.size(18.dp), color = if (danger) colors.error else colors.onSurface)
    }
}
