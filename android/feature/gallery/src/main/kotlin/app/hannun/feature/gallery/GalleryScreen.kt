package app.hannun.feature.gallery

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.hannun.core.designsystem.HannunBackButton
import app.hannun.core.designsystem.HannunButton
import app.hannun.core.designsystem.HannunKoreanText
import app.hannun.core.designsystem.HannunRadii
import app.hannun.core.designsystem.HannunSpacing
import app.hannun.core.designsystem.HannunTextButton
import app.hannun.core.designsystem.LocalHannunPalette
import app.hannun.core.domain.model.GalleryPhoto
import app.hannun.core.domain.usecase.GalleryError
import java.text.DateFormat
import java.util.Date

typealias GalleryImage = @Composable (name: String, description: String, fit: Boolean, modifier: Modifier) -> Unit

@Composable
fun GalleryScreen(
    state: GalleryState,
    onIntent: (GalleryIntent) -> Unit,
    onExit: () -> Unit,
    onTakePhoto: () -> Unit,
    onChoosePhoto: () -> Unit,
    image: GalleryImage,
) {
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var consumedCapture by rememberSaveable { mutableStateOf<String?>(null) }
    var zoom by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(state.latestPhoto) {
        state.latestPhoto?.takeIf { it != consumedCapture }?.let {
            consumedCapture = it
            selected = it
        }
    }
    LaunchedEffect(state.loading, state.photos, selected) {
        if (!state.loading && selected != null && state.photos.none { it.photo == selected }) {
            selected = null
            zoom = false
        }
    }
    val item = state.photos.firstOrNull { it.photo == selected }

    fun back() {
        when {
            zoom -> zoom = false
            selected != null -> selected = null
            else -> onExit()
        }
    }
    BackHandler(onBack = ::back)
    val palette = LocalHannunPalette.current
    Box(Modifier.fillMaxSize().background(palette.background), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.fillMaxSize().widthIn(max = HannunSpacing.MaximumWidth).testTag("gallery-screen")) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = HannunSpacing.Header).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HannunBackButton(stringResource(R.string.gallery_back), ::back)
                Text(
                    stringResource(R.string.gallery_title),
                    Modifier.weight(1f).padding(start = 8.dp).semantics {
                        heading()
                    },
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            if (state.busy) CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
            if (zoom && item != null) {
                GalleryZoom(item, image, Modifier.weight(1f))
            } else if (item != null) {
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Error(state, onIntent)
                    Text(photoDate(item), style = MaterialTheme.typography.labelMedium, color = palette.muted)
                    Surface(shape = RoundedCornerShape(HannunRadii.Card), color = palette.surfaceLow) {
                        image(
                            item.photo,
                            stringResource(R.string.gallery_photo_alt, photoDate(item)),
                            true,
                            Modifier.fillMaxWidth().aspectRatio(
                                4f / 3f,
                            ),
                        )
                    }
                    HannunButton(stringResource(R.string.gallery_enlarge), { zoom = true }, Modifier.fillMaxWidth(), prominent = false)
                    Text(
                        stringResource(R.string.gallery_text_title),
                        Modifier.semantics { heading() },
                        style = MaterialTheme.typography.titleMedium,
                    )
                    val recognized = item.recognizedText
                    when {
                        recognized == null -> Text(stringResource(R.string.gallery_not_read), color = palette.muted)
                        recognized.isBlank() -> Text(stringResource(R.string.gallery_no_text), color = palette.muted)
                        else -> HannunKoreanText(recognized, MaterialTheme.typography.bodyLarge)
                    }
                    if (state.canRead) {
                        HannunButton(
                            stringResource(R.string.gallery_read),
                            { onIntent(GalleryIntent.Read(item.photo)) },
                            Modifier.fillMaxWidth(),
                            !state.busy,
                        )
                        Text(
                            stringResource(R.string.gallery_ocr_privacy),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.muted,
                        )
                    }
                    if (state.canTranslate && recognized != null) {
                        GalleryTranslationPanel(item, state.translation, !state.busy, onIntent)
                    }
                    HannunTextButton(stringResource(R.string.gallery_delete_photo), { deleting = item.photo }, enabled = !state.busy)
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(140.dp),
                    modifier = Modifier.weight(1f).padding(horizontal = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Error(state, onIntent)
                            if (state.photos.isEmpty()) {
                                Text(stringResource(R.string.gallery_intro), style = MaterialTheme.typography.bodyMedium)
                            }
                            HannunButton(stringResource(R.string.gallery_take_photo), onTakePhoto, Modifier.fillMaxWidth(), !state.busy)
                            HannunButton(
                                stringResource(R.string.gallery_choose_photo),
                                onChoosePhoto,
                                Modifier.fillMaxWidth(),
                                !state.busy,
                                prominent = false,
                            )
                            if (!state.loading &&
                                state.photos.isEmpty()
                            ) {
                                Text(stringResource(R.string.gallery_empty), style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                    items(state.photos, key = { it.photo }) { photo ->
                        Surface(
                            onClick = { selected = photo.photo },
                            shape = RoundedCornerShape(HannunRadii.Control),
                            color = palette.surface,
                            modifier = Modifier.fillMaxWidth().testTag("gallery-photo-${photo.photo}"),
                        ) {
                            Column {
                                image(
                                    photo.photo,
                                    stringResource(R.string.gallery_photo_alt, photoDate(photo)),
                                    false,
                                    Modifier.fillMaxWidth().aspectRatio(1f),
                                )
                                Text(photoDate(photo), Modifier.padding(10.dp), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            stringResource(R.string.gallery_storage_note),
                            Modifier.padding(bottom = 24.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.muted,
                        )
                    }
                }
            }
        }
    }
    if (deleting != null) {
        AlertDialog(
            onDismissRequest = { if (!state.busy) deleting = null },
            title = { Text(stringResource(R.string.gallery_delete_photo)) },
            text = { Text(stringResource(R.string.gallery_delete_body)) },
            confirmButton = {
                HannunTextButton(stringResource(R.string.gallery_delete), {
                    deleting?.let { onIntent(GalleryIntent.Delete(it)) }
                    deleting = null
                }, enabled = !state.busy)
            },
            dismissButton = { HannunTextButton(stringResource(R.string.gallery_cancel), { deleting = null }, enabled = !state.busy) },
        )
    }
}

@Composable
private fun Error(
    state: GalleryState,
    onIntent: (GalleryIntent) -> Unit,
) {
    val error = state.error ?: return
    Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
        Text(
            stringResource(
                when (error) {
                    GalleryError.STORAGE -> R.string.gallery_storage_error
                    GalleryError.PHOTO -> R.string.gallery_photo_error
                    GalleryError.READING -> R.string.gallery_read_error
                    GalleryError.MISSING -> R.string.gallery_missing
                },
            ),
            color = LocalHannunPalette.current.error,
        )
        if (state.canRetry) {
            HannunTextButton(
                stringResource(R.string.gallery_retry),
                { onIntent(GalleryIntent.Retry) },
                enabled = !state.busy,
            )
        }
    }
}

@Composable
private fun photoDate(photo: GalleryPhoto): String {
    val locale = LocalConfiguration.current.locales[0]
    return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale).format(Date.from(photo.capturedAt))
}

@Composable
private fun GalleryZoom(
    photo: GalleryPhoto,
    image: GalleryImage,
    modifier: Modifier,
) {
    var scale by rememberSaveable(photo.photo) { mutableStateOf(1f) }
    var x by rememberSaveable(photo.photo) { mutableStateOf(0f) }
    var y by rememberSaveable(photo.photo) { mutableStateOf(0f) }
    var width by rememberSaveable { mutableStateOf(0f) }
    var height by rememberSaveable { mutableStateOf(0f) }
    val label = stringResource(R.string.gallery_zoom)
    Column(modifier.fillMaxWidth().testTag("gallery-zoom")) {
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .clipToBounds()
                .onSizeChanged {
                    width = it.width.toFloat()
                    height = it.height.toFloat()
                    x = 0f
                    y = 0f
                }.pointerInput(photo.photo) {
                    detectTransformGestures { _, pan, factor, _ ->
                        scale = (scale * factor).coerceIn(1f, 4f)
                        x = (x + pan.x).coerceIn(-width * (scale - 1) / 2, width * (scale - 1) / 2)
                        y = (y + pan.y).coerceIn(-height * (scale - 1) / 2, height * (scale - 1) / 2)
                    }
                },
        ) {
            image(
                photo.photo,
                stringResource(R.string.gallery_photo_alt, photoDate(photo)),
                true,
                Modifier.fillMaxSize().graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = x
                    translationY = y
                },
            )
        }
        Column(Modifier.fillMaxWidth().padding(24.dp)) {
            Text(stringResource(R.string.gallery_zoom_level, scale))
            Slider(
                value = scale,
                onValueChange = {
                    scale = it
                    x = 0f
                    y = 0f
                },
                valueRange = 1f..4f,
                modifier =
                    Modifier.semantics {
                        contentDescription =
                            label
                    },
            )
            HannunTextButton(stringResource(R.string.gallery_reset_zoom), {
                scale = 1f
                x = 0f
                y = 0f
            })
        }
    }
}
