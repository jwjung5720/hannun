package app.hannun.feature.gallery

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.hannun.core.designsystem.HannunButton
import app.hannun.core.designsystem.HannunTextButton
import app.hannun.core.designsystem.LocalHannunPalette
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.GalleryPhoto
import app.hannun.core.domain.rules.SignTextFocus
import app.hannun.core.domain.usecase.TranslateSignText
import app.hannun.core.domain.usecase.TranslationError

@Composable
internal fun GalleryTranslationPanel(
    photo: GalleryPhoto,
    translation: GalleryTranslation,
    enabled: Boolean,
    onIntent: (GalleryIntent) -> Unit,
) {
    val language = if (LocalConfiguration.current.locales[0].language == "ja") AppLanguage.JA else AppLanguage.EN
    var text by rememberSaveable(photo.photo, photo.signText) { mutableStateOf(photo.signText.orEmpty()) }
    var confirmDownload by rememberSaveable(photo.photo, language.tag) { mutableStateOf(false) }
    var about by rememberSaveable { mutableStateOf(false) }
    val current =
        translation.takeIf {
            it.request?.let { request -> request.photo == photo.photo && request.text == text && request.language == language } == true
        }
    val valid = text.isNotBlank() && text.trim().length <= TranslateSignText.MAX_TEXT
    val missingModel = current?.error == TranslationError.MODEL_REQUIRED

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.gallery_translation_title),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
        )
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth().testTag("translation-input"),
            label = { Text(stringResource(R.string.gallery_translation_input)) },
            supportingText = { Text(stringResource(R.string.gallery_translation_edit_hint, TranslateSignText.MAX_TEXT)) },
            isError = text.trim().length > TranslateSignText.MAX_TEXT,
            enabled = enabled,
            minLines = 1,
            maxLines = 5,
        )
        HannunButton(
            stringResource(if (missingModel) R.string.gallery_translation_download else R.string.gallery_translate),
            {
                if (missingModel) {
                    confirmDownload = true
                } else {
                    onIntent(GalleryIntent.Translate(photo.photo, text, language))
                }
            },
            Modifier.fillMaxWidth(),
            enabled && valid && current?.busy != true,
        )
        if (current?.busy == true) {
            CircularProgressIndicator()
            Text(stringResource(R.string.gallery_translation_busy), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
        if (current?.error != null) {
            Text(
                stringResource(
                    when (current.error) {
                        TranslationError.MODEL_REQUIRED -> R.string.gallery_translation_model_needed
                        TranslationError.INVALID_TEXT -> R.string.gallery_translation_invalid
                        TranslationError.UNAVAILABLE -> R.string.gallery_translation_error
                    },
                ),
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        // Translating a line the reader was unsure about would present a misreading as a meaning.
        if (text == photo.signText &&
            photo.reading
                ?.lines
                .orEmpty()
                .any { it.selected && SignTextFocus.isUncertain(it) }
        ) {
            Text(stringResource(R.string.gallery_translation_unsure), color = LocalHannunPalette.current.onStudyTag)
        }
        current?.result?.let { result ->
            Text(
                result.text,
                Modifier.testTag("translation-result").semantics {
                    liveRegion = LiveRegionMode.Polite
                },
                style = MaterialTheme.typography.bodyLarge,
            )
            Image(
                painterResource(R.drawable.google_translate_attribution),
                stringResource(R.string.gallery_translation_attribution),
                Modifier.width(180.dp).height(24.dp),
            )
        }
        Text(stringResource(R.string.gallery_translation_warning), style = MaterialTheme.typography.bodySmall)
        HannunTextButton(stringResource(R.string.gallery_translation_about), { about = true })
    }
    if (confirmDownload) {
        AlertDialog(
            onDismissRequest = { confirmDownload = false },
            title = { Text(stringResource(R.string.gallery_translation_download)) },
            text = { Text(stringResource(R.string.gallery_translation_download_info)) },
            confirmButton = {
                HannunTextButton(stringResource(R.string.gallery_translation_download_wifi), {
                    confirmDownload = false
                    onIntent(GalleryIntent.Translate(photo.photo, text, language, allowDownload = true))
                })
            },
            dismissButton = { HannunTextButton(stringResource(R.string.gallery_cancel), { confirmDownload = false }) },
        )
    }
    if (about) {
        AlertDialog(
            onDismissRequest = { about = false },
            title = { Text(stringResource(R.string.gallery_translation_about)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.gallery_translation_privacy))
                    Text(stringResource(R.string.gallery_translation_disclaimer))
                }
            },
            confirmButton = { HannunTextButton(stringResource(R.string.gallery_translation_close), { about = false }) },
        )
    }
}
