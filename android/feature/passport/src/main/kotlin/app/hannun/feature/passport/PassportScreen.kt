package app.hannun.feature.passport

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.dp
import app.hannun.core.designsystem.HannunBackButton
import app.hannun.core.designsystem.HannunButton
import app.hannun.core.designsystem.HannunDialog
import app.hannun.core.designsystem.HannunDraftBadge
import app.hannun.core.designsystem.HannunKoreanText
import app.hannun.core.designsystem.HannunRadii
import app.hannun.core.designsystem.HannunSpacing
import app.hannun.core.designsystem.HannunTextButton
import app.hannun.core.designsystem.LocalHannunPalette
import app.hannun.core.domain.model.DiscoveryMode
import app.hannun.core.domain.model.MissionId

/** Shows an app-private photo by file name; the app supplies the image loader. */
typealias PassportPhoto = @Composable (name: String, description: String, modifier: Modifier) -> Unit

@Composable
fun PassportScreen(
    state: PassportState,
    onIntent: (PassportIntent) -> Unit,
    onExit: () -> Unit,
    onTakePhoto: () -> Unit,
    onChoosePhoto: () -> Unit,
    photo: PassportPhoto = { _, _, _ -> },
) {
    val palette = LocalHannunPalette.current
    val draft = state.draft
    val back = {
        when {
            state.delete != null -> onIntent(PassportIntent.DismissDelete)
            draft != null -> onIntent(PassportIntent.Back)
            else -> onExit()
        }
    }
    BackHandler(onBack = back)
    Box(Modifier.fillMaxSize().background(palette.background), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = HannunSpacing.MaximumWidth).fillMaxSize().testTag("passport-screen")) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = HannunSpacing.Header).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HannunBackButton(stringResource(R.string.passport_back), back, enabled = !state.busy)
                Text(
                    stringResource(R.string.passport_title),
                    Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                state.error?.let { ErrorBanner(it, state.canRetry, !state.busy, onIntent) }
                when {
                    state.loading -> CircularProgressIndicator()
                    draft != null -> RecordFlow(state, draft, onIntent, onTakePhoto, onChoosePhoto, photo)
                    else -> Overview(state, onIntent, photo)
                }
            }
        }
    }
    when (val request = state.delete) {
        null -> Unit
        else ->
            HannunDialog(
                stringResource(if (request is DeleteRequest.All) R.string.passport_delete_all_title else R.string.passport_delete_title),
                stringResource(R.string.passport_delete_body),
                stringResource(R.string.passport_delete),
                stringResource(R.string.passport_cancel),
                { onIntent(PassportIntent.ConfirmDelete) },
                { onIntent(PassportIntent.DismissDelete) },
            )
    }
}

@Composable
private fun ErrorBanner(
    error: PassportError,
    canRetry: Boolean,
    enabled: Boolean,
    onIntent: (PassportIntent) -> Unit,
) {
    val palette = LocalHannunPalette.current
    Surface(color = palette.primarySoft, shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
            Text(
                stringResource(
                    when (error) {
                        PassportError.STORAGE -> R.string.passport_storage_error
                        PassportError.CONTENT -> R.string.passport_content_error
                        PassportError.PHOTO -> R.string.passport_photo_error
                    },
                ),
                color = palette.error,
                style = MaterialTheme.typography.bodyMedium,
            )
            if (canRetry) {
                HannunTextButton(stringResource(R.string.passport_retry), { onIntent(PassportIntent.Retry) }, enabled = enabled)
            } else {
                HannunTextButton(stringResource(R.string.passport_dismiss), { onIntent(PassportIntent.DismissError) }, enabled = enabled)
            }
        }
    }
}

@Composable
private fun missionTitle(id: MissionId) =
    stringResource(
        when (id) {
            MissionId.SUBWAY -> R.string.passport_mission_subway
            MissionId.CAFE -> R.string.passport_mission_cafe
            MissionId.FACILITY -> R.string.passport_mission_facility
        },
    )

@Composable
private fun ColumnScope.Overview(
    state: PassportState,
    onIntent: (PassportIntent) -> Unit,
    photo: PassportPhoto,
) {
    val palette = LocalHannunPalette.current
    Text(stringResource(R.string.passport_intro), style = MaterialTheme.typography.bodyMedium, color = palette.muted)
    if (state.available) {
        HannunButton(
            stringResource(R.string.passport_record),
            { onIntent(PassportIntent.StartRecord) },
            Modifier.fillMaxWidth(),
            !state.busy,
            trailingArrow = true,
        )
    } else {
        Text(stringResource(R.string.passport_unavailable), style = MaterialTheme.typography.bodyLarge)
    }
    if (state.missions.isNotEmpty()) {
        Text(stringResource(R.string.passport_missions), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        state.missions.forEach { mission ->
            Surface(color = palette.surface, shape = RoundedCornerShape(HannunRadii.Card), border = BorderStroke(1.dp, palette.border)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(missionTitle(mission.id), style = MaterialTheme.typography.titleSmall)
                    Text(
                        if (mission.complete) {
                            stringResource(R.string.passport_mission_done)
                        } else {
                            stringResource(R.string.passport_mission_count, mission.found.size, mission.signs.size)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (mission.complete) palette.secondary else palette.muted,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        mission.signs.forEach { sign ->
                            val found = sign.id in mission.found
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (found) palette.ratingKnown else palette.surfaceLow,
                                contentColor = if (found) palette.onRatingKnown else palette.onSurface,
                            ) {
                                HannunKoreanText(
                                    sign.korean,
                                    MaterialTheme.typography.titleSmall,
                                    Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    Text(stringResource(R.string.passport_finds), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
    if (state.entries.isEmpty()) {
        Text(stringResource(R.string.passport_empty), style = MaterialTheme.typography.bodyMedium, color = palette.muted)
    }
    state.entries.forEach { entry -> Entry(entry, !state.busy, onIntent, photo) }
    if (state.entries.isNotEmpty()) {
        HannunTextButton(stringResource(R.string.passport_delete_all), { onIntent(PassportIntent.DeleteAll) }, enabled = !state.busy)
    }
}

@Composable
private fun Entry(
    entry: PassportEntry,
    enabled: Boolean,
    onIntent: (PassportIntent) -> Unit,
    photo: PassportPhoto,
) {
    val palette = LocalHannunPalette.current
    val discovery = entry.discovery
    val card = entry.card
    Surface(color = palette.surface, shape = RoundedCornerShape(HannunRadii.Card), border = BorderStroke(1.dp, palette.border)) {
        Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            discovery.photo?.let { name ->
                photo(name, passportPhotoDescription(card?.korean), Modifier.size(64.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (card != null) {
                    HannunKoreanText(card.korean, MaterialTheme.typography.titleLarge)
                    Text(card.meaning, style = MaterialTheme.typography.bodyMedium.copy(localeList = LocaleList(card.language.tag)))
                } else {
                    Text(stringResource(R.string.passport_missing_card), style = MaterialTheme.typography.bodyMedium, color = palette.muted)
                }
                Text(
                    stringResource(
                        when {
                            discovery.mode == DiscoveryMode.HELPED -> R.string.passport_helped
                            discovery.guessedCorrectly == true -> R.string.passport_guessed_right
                            else -> R.string.passport_guessed_wrong
                        },
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.brandInk,
                )
                discovery.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = palette.muted) }
                val label = stringResource(R.string.passport_delete_label, card?.korean ?: "")
                HannunTextButton(
                    stringResource(R.string.passport_delete),
                    { onIntent(PassportIntent.Delete(discovery.id)) },
                    Modifier.semantics { contentDescription = label },
                    enabled,
                )
            }
        }
    }
}

@Composable
private fun ColumnScope.RecordFlow(
    state: PassportState,
    draft: RecordDraft,
    onIntent: (PassportIntent) -> Unit,
    onTakePhoto: () -> Unit,
    onChoosePhoto: () -> Unit,
    photo: PassportPhoto,
) {
    val palette = LocalHannunPalette.current
    val enabled = !state.busy
    draft.photo?.let { name ->
        photo(name, passportPhotoDescription(state.picked?.korean), Modifier.fillMaxWidth().heightIn(max = 220.dp))
    }
    when (draft.step) {
        RecordStep.PHOTO -> {
            Heading(stringResource(R.string.passport_step_photo))
            HannunButton(stringResource(R.string.passport_take_photo), onTakePhoto, Modifier.fillMaxWidth(), enabled)
            HannunButton(stringResource(R.string.passport_choose_photo), onChoosePhoto, Modifier.fillMaxWidth(), enabled, prominent = false)
            Text(stringResource(R.string.passport_photo_privacy), style = MaterialTheme.typography.bodySmall, color = palette.muted)
            HannunTextButton(
                stringResource(if (draft.photo == null) R.string.passport_skip_photo else R.string.passport_continue),
                { onIntent(PassportIntent.SkipPhoto) },
                enabled = enabled,
            )
        }
        RecordStep.WORD -> {
            Heading(stringResource(R.string.passport_step_word))
            if (draft.photo != null && state.canRead) PhotoReading(state, enabled, onIntent)
            OutlinedTextField(
                draft.query,
                { onIntent(PassportIntent.Query(it)) },
                Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.passport_search)) },
                singleLine = true,
            )
            if (state.words.isEmpty()) Text(stringResource(R.string.passport_no_match), color = palette.muted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.words.forEach { word ->
                    Surface(
                        onClick = { onIntent(PassportIntent.PickWord(word.id)) },
                        enabled = enabled,
                        shape = RoundedCornerShape(HannunRadii.Control),
                        color = palette.surface,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.heightIn(min = HannunSpacing.Touch),
                    ) {
                        HannunKoreanText(
                            word.korean,
                            MaterialTheme.typography.titleLarge,
                            Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }
        RecordStep.MODE -> {
            Heading(stringResource(R.string.passport_step_mode))
            PickedWord(state)
            HannunButton(
                stringResource(R.string.passport_guess_first),
                { onIntent(PassportIntent.GuessFirst) },
                Modifier.fillMaxWidth(),
                enabled,
            )
            HannunButton(
                stringResource(R.string.passport_show_meaning),
                { onIntent(PassportIntent.ShowMeaning) },
                Modifier.fillMaxWidth(),
                enabled,
                prominent = false,
            )
        }
        RecordStep.GUESS -> {
            Heading(stringResource(R.string.passport_step_guess))
            PickedWord(state)
            state.guesses.forEach { option ->
                Surface(
                    onClick = { onIntent(PassportIntent.Guess(option.id)) },
                    enabled = enabled,
                    shape = RoundedCornerShape(HannunRadii.Control),
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth().heightIn(min = HannunSpacing.Button),
                ) {
                    Text(
                        option.meaning,
                        Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                        style = MaterialTheme.typography.bodyLarge.copy(localeList = LocaleList(option.language.tag)),
                    )
                }
            }
        }
        RecordStep.REVEAL -> state.reveal?.let { Revealed(it, draft, enabled, onIntent) }
    }
    if (draft.step != RecordStep.REVEAL) {
        HannunTextButton(stringResource(R.string.passport_cancel), { onIntent(PassportIntent.Cancel) }, enabled = enabled)
    }
}

@Composable
private fun passportPhotoDescription(korean: String?): String =
    korean?.let { stringResource(R.string.passport_photo_alt, it) }
        ?: stringResource(R.string.passport_unidentified_photo_alt)

/** On-device text reading, run only when asked; its finds are Korean choices, never meanings. */
@Composable
private fun PhotoReading(
    state: PassportState,
    enabled: Boolean,
    onIntent: (PassportIntent) -> Unit,
) {
    val palette = LocalHannunPalette.current
    if (!state.readFinished) {
        HannunButton(
            stringResource(R.string.passport_find_in_photo),
            { onIntent(PassportIntent.FindInPhoto) },
            Modifier.fillMaxWidth(),
            enabled,
            prominent = false,
        )
        Text(stringResource(R.string.passport_read_privacy), style = MaterialTheme.typography.bodySmall, color = palette.muted)
        if (state.busy) CircularProgressIndicator()
        return
    }
    Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.suggestions.isEmpty()) {
            Text(stringResource(R.string.passport_found_nothing), style = MaterialTheme.typography.bodyMedium, color = palette.muted)
        } else {
            Text(stringResource(R.string.passport_found_in_photo), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.suggestions.forEach { word ->
                    Surface(
                        onClick = { onIntent(PassportIntent.PickWord(word.id)) },
                        enabled = enabled,
                        shape = RoundedCornerShape(HannunRadii.Control),
                        color = palette.primarySoft,
                        contentColor = palette.brandInk,
                        modifier = Modifier.heightIn(min = HannunSpacing.Touch),
                    ) {
                        HannunKoreanText(
                            word.korean,
                            MaterialTheme.typography.titleLarge,
                            Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Heading(text: String) {
    Text(text, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
}

/** The Korean the learner picked; its meaning stays hidden until they choose how to check. */
@Composable
private fun PickedWord(state: PassportState) {
    val korean = state.picked?.korean ?: return
    val palette = LocalHannunPalette.current
    Surface(color = palette.surface, shape = RoundedCornerShape(HannunRadii.Control), border = BorderStroke(1.dp, palette.border)) {
        HannunKoreanText(korean, MaterialTheme.typography.headlineMedium, Modifier.fillMaxWidth().padding(20.dp))
    }
}

@Composable
private fun Revealed(
    reveal: Reveal,
    draft: RecordDraft,
    enabled: Boolean,
    onIntent: (PassportIntent) -> Unit,
) {
    val palette = LocalHannunPalette.current
    val translated = LocaleList(reveal.card.language.tag)
    Surface(color = palette.surface, shape = RoundedCornerShape(HannunRadii.Card), border = BorderStroke(1.dp, palette.border)) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            HannunDraftBadge(reveal.card.draft)
            HannunKoreanText(reveal.card.korean, MaterialTheme.typography.headlineMedium)
            Text(reveal.card.meaning, style = MaterialTheme.typography.titleLarge.copy(localeList = translated))
            Text(reveal.card.context, style = MaterialTheme.typography.bodyMedium.copy(localeList = translated), color = palette.muted)
        }
    }
    reveal.correct?.let { correct ->
        Surface(color = palette.resultNote, contentColor = palette.onResultNote, shape = RoundedCornerShape(HannunRadii.Control)) {
            Column(
                Modifier.fillMaxWidth().padding(16.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    stringResource(if (correct) R.string.passport_correct else R.string.passport_incorrect),
                    style = MaterialTheme.typography.titleMedium,
                )
                if (!correct) {
                    reveal.guess?.let {
                        Text(
                            stringResource(R.string.passport_your_guess, it.meaning),
                            style = MaterialTheme.typography.bodyMedium.copy(localeList = translated),
                        )
                    }
                }
            }
        }
    }
    OutlinedTextField(
        draft.note,
        { onIntent(PassportIntent.Note(it)) },
        Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.passport_note)) },
        placeholder = { Text(stringResource(R.string.passport_note_hint)) },
    )
    HannunButton(stringResource(R.string.passport_save), {
        onIntent(PassportIntent.Save)
    }, Modifier.fillMaxWidth(), enabled, trailingArrow = true)
    HannunTextButton(stringResource(R.string.passport_cancel), { onIntent(PassportIntent.Cancel) }, enabled = enabled)
}
