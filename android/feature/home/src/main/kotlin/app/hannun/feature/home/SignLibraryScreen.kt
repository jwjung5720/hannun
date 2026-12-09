package app.hannun.feature.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.dp
import app.hannun.core.designsystem.HannunButton
import app.hannun.core.designsystem.HannunChip
import app.hannun.core.designsystem.HannunDraftBadge
import app.hannun.core.designsystem.HannunIcon
import app.hannun.core.designsystem.HannunImmersiveDialog
import app.hannun.core.designsystem.HannunKorean
import app.hannun.core.designsystem.HannunSpacing
import app.hannun.core.designsystem.HannunSymbol
import app.hannun.core.designsystem.HannunTextButton
import app.hannun.core.designsystem.LocalHannunPalette
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.AudioState
import app.hannun.core.domain.model.AudioStatus
import app.hannun.core.domain.model.Category
import app.hannun.core.domain.model.CategoryFilter
import app.hannun.core.domain.model.LocalizedCard
import app.hannun.core.domain.model.PublicationStatus
import app.hannun.core.domain.usecase.SearchSigns
import coil3.ImageLoader
import coil3.compose.AsyncImage

data class LibraryState(
    val cards: List<LocalizedCard> = emptyList(),
    val loading: Boolean = true,
    val error: Boolean = false,
    val showJapaneseReading: Boolean = true,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignLibraryScreen(
    state: LibraryState,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    onPlay: (LocalizedCard) -> Unit,
    onStop: () -> Unit,
    onCopy: (String) -> Unit,
    audio: AudioState,
    imageLoader: ImageLoader,
    imageModel: (String) -> Any = { it },
    showBack: Boolean = true,
    copySucceeded: Boolean? = null,
) {
    val colors = LocalHannunPalette.current
    var query by rememberSaveable { mutableStateOf("") }
    var categoryName by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var fullPhoto by rememberSaveable(selectedId) { mutableStateOf(false) }
    val category = Category.entries.firstOrNull { it.name == categoryName }
    val results = remember(state.cards, query, category) { SearchSigns()(state.cards, query, category) }
    val selected = state.cards.firstOrNull { it.card.id.value == selectedId }
    val keyboard = LocalSoftwareKeyboardController.current

    fun closeDetail() {
        onStop()
        selectedId = null
    }
    Surface(Modifier.fillMaxSize(), color = colors.background) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = HannunSpacing.MaximumWidth).fillMaxSize().padding(horizontal = 20.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (showBack) {
                        IconButton(
                            onBack,
                            Modifier.size(HannunSpacing.Touch),
                        ) { HannunIcon(HannunSymbol.BACK, stringResource(R.string.library_back)) }
                    } else {
                        HannunIcon(HannunSymbol.EXPLORE, modifier = Modifier.size(24.dp))
                    }
                    Text(
                        stringResource(
                            R.string.library_title,
                        ),
                        style = MaterialTheme.typography.headlineSmall,
                        modifier =
                            Modifier.weight(1f).semantics {
                                heading()
                            },
                    )
                }
                OutlinedTextField(
                    query,
                    { query = it },
                    Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.library_search)) },
                    leadingIcon = { HannunIcon(HannunSymbol.SEARCH) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(
                                { query = "" },
                            ) { HannunIcon(HannunSymbol.CLOSE, stringResource(R.string.library_clear)) }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                )
                LazyRow(Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { HannunChip(stringResource(R.string.library_all), category == null, { categoryName = null }) }
                    items(Category.entries.filter { entry -> state.cards.any { it.card.category == entry } }) { entry ->
                        HannunChip(categoryLabel(CategoryFilter.Only(entry)), category == entry, { categoryName = entry.name })
                    }
                }
                LazyColumn(Modifier.weight(1f).testTag("sign-list"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (state.loading) {
                        item {
                            CircularProgressIndicator(Modifier.padding(20.dp))
                            Text(stringResource(R.string.home_loading))
                        }
                    } else if (state.error) {
                        item {
                            Text(stringResource(R.string.home_content_error))
                            HannunButton(stringResource(R.string.home_retry), onRetry)
                        }
                    } else {
                        item {
                            Text(
                                pluralStringResource(R.plurals.library_count, results.size, results.size),
                                Modifier.padding(vertical = 4.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.muted,
                            )
                        }
                        if (results.isEmpty()) {
                            item {
                                Column(
                                    Modifier.fillMaxWidth().padding(vertical = 24.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    HannunIcon(HannunSymbol.SEARCH)
                                    Text(
                                        stringResource(if (state.cards.isEmpty()) R.string.library_empty else R.string.library_no_results),
                                        style = MaterialTheme.typography.titleLarge,
                                    )
                                    Text(stringResource(R.string.library_search_hint), color = colors.muted)
                                    if (state.cards.isNotEmpty()) {
                                        HannunTextButton(stringResource(R.string.library_reset), {
                                            query = ""
                                            categoryName =
                                                null
                                        })
                                    }
                                }
                            }
                        }
                        items(results, key = { it.card.id.value }) { card ->
                            Surface(
                                onClick = {
                                    keyboard?.hide()
                                    onStop()
                                    selectedId = card.card.id.value
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = colors.surface,
                                border = BorderStroke(1.dp, colors.border),
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    SignPhoto(card, imageLoader, imageModel, Modifier.size(76.dp).clip(RoundedCornerShape(12.dp)))
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        KoreanText(card.card.koreanText)
                                        Text(
                                            localizedText(card.content.translation.meaning, card.content.language),
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                        Text(
                                            categoryLabel(CategoryFilter.Only(card.card.category)),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.muted,
                                        )
                                        HannunDraftBadge(card.content.translation.status != PublicationStatus.PUBLISHED)
                                        if (card.content.fellBack) {
                                            Text(
                                                stringResource(R.string.library_english_fallback),
                                                style = MaterialTheme.typography.labelSmall,
                                            )
                                        }
                                    }
                                    HannunIcon(HannunSymbol.OPEN, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        item { Spacer(Modifier.height(20.dp)) }
                    }
                }
            }
        }
    }
    if (selected != null) {
        ModalBottomSheet(
            onDismissRequest = { closeDetail() },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.background,
            dragHandle = null,
        ) {
            HannunImmersiveDialog()
            Column(Modifier.fillMaxWidth().fillMaxHeight(0.92f)) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        categoryLabel(CategoryFilter.Only(selected.card.category)),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.weight(1f),
                        color = colors.brandInk,
                    )
                    HannunDraftBadge(selected.content.translation.status != PublicationStatus.PUBLISHED)
                    IconButton({ closeDetail() }) { HannunIcon(HannunSymbol.CLOSE, stringResource(R.string.library_close)) }
                }
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    KoreanText(selected.card.koreanText, large = true)
                    Text(
                        localizedText(selected.content.translation.meaning, selected.content.language),
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    if (state.showJapaneseReading &&
                        selected.content.language == AppLanguage.JA
                    ) {
                        selected.content.translation.reading
                            ?.let { Text(it, color = colors.muted) }
                    }
                    if (selected.content.fellBack) Text(stringResource(R.string.library_english_fallback), color = colors.brandInk)
                    Text(localizedText(selected.content.translation.context, selected.content.language), color = colors.muted)
                    selected.content.translation.note
                        ?.let { Text(localizedText(it, selected.content.language), color = colors.muted) }
                    Surface(shape = RoundedCornerShape(20.dp), color = colors.secondarySoft) {
                        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                stringResource(R.string.library_phrase),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.secondary,
                            )
                            KoreanText(selected.content.translation.phraseKorean)
                            Text(localizedText(selected.content.translation.phraseText, selected.content.language))
                        }
                    }
                    SignPhoto(
                        selected,
                        imageLoader,
                        imageModel,
                        Modifier
                            .fillMaxWidth()
                            .then(
                                if (fullPhoto) Modifier.aspectRatio(4f / 3f) else Modifier.height(144.dp),
                            ).clip(RoundedCornerShape(20.dp)),
                        if (fullPhoto) ContentScale.Fit else ContentScale.Crop,
                    )
                    HannunTextButton(stringResource(if (fullPhoto) R.string.library_photo_less else R.string.library_photo_more), {
                        fullPhoto =
                            !fullPhoto
                    }, Modifier.fillMaxWidth())
                }
                Surface(color = colors.surface, border = BorderStroke(1.dp, colors.border)) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
                        val playing = audio.status == AudioStatus.PLAYING || audio.status == AudioStatus.LOADING
                        HannunButton(stringResource(if (playing) R.string.library_stop else R.string.library_play), {
                            if (playing) onStop() else onPlay(selected)
                        }, Modifier.fillMaxWidth())
                        if (audio.status ==
                            AudioStatus.ERROR
                        ) {
                            Text(stringResource(R.string.library_audio_error), Modifier.padding(top = 8.dp), color = colors.error)
                        }
                        HannunTextButton(stringResource(R.string.library_copy), {
                            onCopy(
                                selected.content.translation.phraseKorean + "\n" + selected.content.translation.phraseText,
                            )
                        }, Modifier.fillMaxWidth())
                        copySucceeded?.let { succeeded ->
                            Text(
                                stringResource(if (succeeded) R.string.library_copied else R.string.library_copy_error),
                                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                color = if (succeeded) colors.onSurface else colors.error,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun localizedText(
    text: String,
    language: AppLanguage,
): AnnotatedString = AnnotatedString(text, SpanStyle(localeList = LocaleList(language.tag)))

@Composable
private fun SignPhoto(
    card: LocalizedCard,
    imageLoader: ImageLoader,
    imageModel: (String) -> Any,
    modifier: Modifier,
    scale: ContentScale = ContentScale.Crop,
) {
    var failed by remember(card.card.image) { mutableStateOf(false) }
    Box(modifier) {
        Surface(Modifier.fillMaxSize(), color = LocalHannunPalette.current.surfaceLow) {
            if (failed) Box(contentAlignment = Alignment.Center) { KoreanText(card.card.koreanText) }
        }
        AsyncImage(
            model = imageModel(card.card.image),
            imageLoader = imageLoader,
            contentDescription = card.content.translation.alt,
            modifier = Modifier.fillMaxSize(),
            contentScale = scale,
            onError = { failed = true },
            onSuccess = { failed = false },
        )
    }
}

@Composable
private fun KoreanText(
    text: String,
    large: Boolean = false,
) {
    Text(
        AnnotatedString(text, SpanStyle(localeList = LocaleList("ko"))),
        fontFamily = HannunKorean,
        style = if (large) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.titleLarge,
    )
}
