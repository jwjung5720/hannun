package app.hannun.feature.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.hannun.core.designsystem.HannunSpacing
import app.hannun.core.designsystem.HannunTextButton
import app.hannun.core.designsystem.LocalHannunPalette

@Composable
fun PrivacyScreen(onBack: () -> Unit) {
    val colors = LocalHannunPalette.current
    BackHandler(onBack = onBack)
    Box(Modifier.fillMaxSize().background(colors.background), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = HannunSpacing.MaximumWidth).fillMaxSize()) {
            SettingsHeader(stringResource(R.string.settings_privacy_information), onBack)
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                listOf(
                    R.string.privacy_storage_title to R.string.privacy_storage_body,
                    R.string.privacy_analytics_title to R.string.privacy_analytics_body,
                    R.string.privacy_audio_title to R.string.privacy_audio_body,
                    R.string.privacy_updates_title to R.string.privacy_updates_body,
                    R.string.privacy_reset_title to R.string.privacy_reset_body,
                    R.string.privacy_passport_title to R.string.privacy_passport_body,
                    R.string.privacy_reports_title to R.string.privacy_reports_body,
                    R.string.privacy_photos_title to R.string.privacy_photos_body,
                ).forEach { (title, body) ->
                    SettingsGroup(stringResource(title)) {
                        Text(
                            stringResource(body),
                            Modifier.padding(18.dp),
                            color = colors.muted,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                HannunTextButton(stringResource(R.string.settings_back), onBack, Modifier.fillMaxWidth())
            }
        }
    }
}
