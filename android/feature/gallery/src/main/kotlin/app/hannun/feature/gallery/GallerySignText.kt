package app.hannun.feature.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.hannun.core.designsystem.HannunButton
import app.hannun.core.designsystem.HannunKoreanText
import app.hannun.core.designsystem.HannunTextButton
import app.hannun.core.designsystem.LocalHannunPalette
import app.hannun.core.domain.model.GalleryPhoto
import app.hannun.core.domain.model.SignTextReading
import app.hannun.core.domain.rules.SignTextFocus

private fun GalleryPhoto.boxedReading(): SignTextReading? =
    reading?.takeIf { it.width > 0 && it.height > 0 && it.lines.any { line -> line.box != null } }

/** The photo with a tappable box for each recognized line; chosen lines are the sign text. */
@Composable
internal fun GalleryPhotoWithLines(
    item: GalleryPhoto,
    image: GalleryImage,
    description: String,
    enabled: Boolean,
    onIntent: (GalleryIntent) -> Unit,
) {
    val palette = LocalHannunPalette.current
    BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(4f / 3f)) {
        image(item.photo, description, true, Modifier.matchParentSize())
        val reading = item.boxedReading() ?: return@BoxWithConstraints
        // The image is drawn with ContentScale.Fit; place the boxes over the fitted image, not the letterbox.
        val ratio = reading.width.toFloat() / reading.height
        val fitWidth = if (maxWidth / maxHeight > ratio) maxHeight * ratio else maxWidth
        val fitHeight = if (maxWidth / maxHeight > ratio) maxHeight else maxWidth / ratio
        Box(Modifier.size(fitWidth, fitHeight).align(Alignment.Center)) {
            reading.lines.forEachIndexed { index, line ->
                val box = line.box ?: return@forEachIndexed
                val unsure = SignTextFocus.isUncertain(line)
                val label =
                    stringResource(if (unsure) R.string.gallery_line_label_unsure else R.string.gallery_line_label, line.text)
                val color = if (line.selected) palette.largeAccent else Color.White
                val stroke = if (line.selected) 3.dp else 1.5.dp
                Box(
                    Modifier
                        .offset(fitWidth * box.left, fitHeight * box.top)
                        .size(fitWidth * (box.right - box.left), fitHeight * (box.bottom - box.top))
                        .background(if (line.selected) palette.largeAccent.copy(alpha = 0.2f) else Color.Black.copy(alpha = 0.15f))
                        .then(
                            if (unsure) {
                                Modifier.drawBehind {
                                    val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
                                    drawRoundRect(
                                        color,
                                        cornerRadius = CornerRadius(4.dp.toPx()),
                                        style = Stroke(stroke.toPx(), pathEffect = dash),
                                    )
                                }
                            } else {
                                Modifier.border(stroke, color, RoundedCornerShape(4.dp))
                            },
                        ).toggleable(line.selected, enabled = enabled, role = Role.Checkbox) {
                            onIntent(GalleryIntent.SelectLine(item.photo, index, it))
                        }.semantics { contentDescription = label },
                )
            }
        }
    }
}

/** The chosen sign lettering, with every recognized line available as a checklist. */
@Composable
internal fun GallerySignText(
    item: GalleryPhoto,
    enabled: Boolean,
    onIntent: (GalleryIntent) -> Unit,
    onRetake: () -> Unit,
) {
    val palette = LocalHannunPalette.current
    val reading = item.boxedReading()
    var showAll by rememberSaveable(item.photo) { mutableStateOf(false) }
    val sign = item.signText.orEmpty()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (sign.isBlank() && reading != null) {
            Text(stringResource(R.string.gallery_sign_text_none), Modifier.testTag("sign-text"), color = palette.muted)
        } else {
            Box(Modifier.testTag("sign-text").semantics(mergeDescendants = true) {}) {
                HannunKoreanText(sign, MaterialTheme.typography.headlineSmall)
            }
        }
        if (reading == null) return@Column
        Text(stringResource(R.string.gallery_sign_text_hint), style = MaterialTheme.typography.bodySmall, color = palette.muted)
        if (SignTextFocus.hasUncertain(reading)) {
            // Learners cannot be expected to correct Korean; a better photo is the fix they can make.
            Surface(shape = RoundedCornerShape(12.dp), color = palette.studyTag) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.gallery_unsure_note), color = palette.onStudyTag)
                    HannunButton(stringResource(R.string.gallery_retake), onRetake, Modifier.fillMaxWidth(), enabled, prominent = false)
                }
            }
        }
        HannunTextButton(
            stringResource(if (showAll) R.string.gallery_all_lines_hide else R.string.gallery_all_lines_show),
            { showAll = !showAll },
        )
        if (showAll) {
            reading.lines.forEachIndexed { index, line ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .toggleable(line.selected, enabled = enabled, role = Role.Checkbox) {
                            onIntent(GalleryIntent.SelectLine(item.photo, index, it))
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Checkbox(line.selected, onCheckedChange = null, enabled = enabled)
                    Column {
                        HannunKoreanText(line.text, MaterialTheme.typography.bodyLarge)
                        if (SignTextFocus.isUncertain(line)) {
                            Text(
                                stringResource(R.string.gallery_line_unsure),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.muted,
                            )
                        }
                    }
                }
            }
        }
    }
}
