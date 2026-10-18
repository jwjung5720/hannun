package app.hannun.feature.learn

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import app.hannun.core.designsystem.LocalHannunPalette
import coil3.ImageLoader
import coil3.compose.AsyncImage

@Composable
internal fun PhotoZoomDialog(
    card: CardUi,
    imageLoader: ImageLoader,
    imageModel: (String) -> Any,
    onClose: () -> Unit,
) {
    val palette = LocalHannunPalette.current
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    var transform by rememberSaveable(
        card.id.value,
        stateSaver =
            listSaver<ZoomTransform, Float>(
                save = { listOf(it.scale, it.x, it.y) },
                restore = { ZoomTransform(it[0], it[1], it[2]) },
            ),
    ) { mutableStateOf(ZoomTransform()) }
    Dialog(onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val view = LocalView.current
        SideEffect {
            (view.parent as? DialogWindowProvider)?.window?.let { window ->
                WindowCompat.getInsetsController(window, view).apply {
                    hide(WindowInsetsCompat.Type.systemBars())
                    systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                }
            }
        }
        Surface(Modifier.fillMaxSize(), color = palette.zoomSurface, contentColor = palette.onZoomSurface) {
            Column {
                Row(Modifier.fillMaxWidth().height(70.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.learn_zoom_title),
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    LearningIconButton(
                        R.string.learn_zoom_close,
                        LearnSymbol.CLOSE,
                        true,
                        foreground = palette.onZoomSurface,
                        onClick = onClose,
                    )
                }
                BoxWithConstraints(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clipToBounds()
                        .onSizeChanged { viewport = it }
                        .testTag("learn-zoom-viewport"),
                ) {
                    val density = LocalDensity.current.density
                    val width = maxWidth.value * density
                    val height = maxHeight.value * density
                    LaunchedEffect(width, height) { transform = transform.update(transform.scale, 0f, 0f, width, height) }
                    Box(
                        Modifier
                            .fillMaxSize()
                            .pointerInput(card.id, width, height) {
                                detectTapGestures(onDoubleTap = { transform = transform.doubleTap(width, height) })
                            }.pointerInput(card.id, width, height) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    transform = transform.update(transform.scale * zoom, pan.x, pan.y, width, height)
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier.fillMaxWidth().aspectRatio(4f / 3f).graphicsLayer {
                                scaleX = transform.scale
                                scaleY = transform.scale
                                translationX = transform.x
                                translationY = transform.y
                            },
                        ) {
                            AsyncImage(
                                imageModel(card.image),
                                card.alt.ifBlank { stringResource(R.string.learn_zoom_photo, card.korean) },
                                imageLoader,
                                Modifier.fillMaxSize(),
                                contentScale = ContentScale.Fit,
                            )
                            Canvas(Modifier.fillMaxSize()) {
                                val focus = card.focus
                                drawRoundRect(
                                    palette.onZoomSurface,
                                    Offset((size.width * focus.x).toFloat(), (size.height * focus.y).toFloat()),
                                    Size((size.width * focus.width).toFloat(), (size.height * focus.height).toFloat()),
                                    CornerRadius(4.dp.toPx()),
                                    style = Stroke(2.dp.toPx()),
                                )
                            }
                        }
                    }
                }
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val label = stringResource(R.string.learn_zoom_level)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(stringResource(R.string.learn_zoom_label), style = MaterialTheme.typography.labelLarge)
                        Slider(
                            transform.scale,
                            { transform = transform.update(it, 0f, 0f, viewport.width.toFloat(), viewport.height.toFloat()) },
                            Modifier.weight(1f).heightIn(min = 48.dp).semantics { contentDescription = label },
                            valueRange = 1f..4f,
                            steps = 29,
                            colors = SliderDefaults.colors(thumbColor = palette.onZoomSurface, activeTrackColor = palette.onZoomSurface),
                        )
                        OutlinedButton(
                            { transform = ZoomTransform() },
                            Modifier.heightIn(min = 48.dp),
                            border = BorderStroke(1.dp, palette.zoomOutline),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.onZoomSurface),
                        ) { Text(stringResource(R.string.learn_zoom_reset)) }
                    }
                    Text(stringResource(R.string.learn_zoom_hint), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
