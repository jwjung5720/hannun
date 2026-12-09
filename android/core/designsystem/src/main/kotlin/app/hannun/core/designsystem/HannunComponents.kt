package app.hannun.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun HannunButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    trailingArrow: Boolean = false,
    prominent: Boolean = true,
) {
    val palette = LocalHannunPalette.current
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = HannunSpacing.Button),
        shape = RoundedCornerShape(HannunRadii.Control),
        colors =
            ButtonDefaults.buttonColors(
                containerColor = if (prominent) palette.primary else palette.surfaceLow,
                contentColor = if (prominent) palette.onPrimary else palette.onSurface,
            ),
        border = if (prominent) null else BorderStroke(1.dp, palette.border),
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        if (trailingArrow) {
            Spacer(Modifier.size(8.dp))
            HannunArrow(color = LocalContentColor.current)
        }
    }
}

@Composable
fun HannunDraftBadge(
    unreviewed: Boolean,
    modifier: Modifier = Modifier,
) {
    if (unreviewed) {
        val palette = LocalHannunPalette.current
        Surface(modifier, shape = RoundedCornerShape(8.dp), color = palette.studyTag, contentColor = palette.onStudyTag) {
            Text(
                stringResource(R.string.content_draft_label),
                Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@Composable
fun HannunTextButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = HannunSpacing.Touch),
        colors = ButtonDefaults.textButtonColors(contentColor = LocalHannunPalette.current.brandInk),
    ) { Text(label, style = MaterialTheme.typography.labelLarge) }
}

@Composable
fun HannunChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val palette = LocalHannunPalette.current
    Box(
        modifier
            .heightIn(min = HannunSpacing.Touch)
            .selectable(selected, enabled = enabled, role = Role.Checkbox, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.padding(vertical = 4.dp),
            shape = CircleShape,
            color = if (selected) palette.primarySoft else palette.surfaceLow,
            contentColor = if (selected) palette.brandInk else palette.muted,
        ) {
            Box(Modifier.heightIn(min = 40.dp).padding(horizontal = 14.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
                Text(label, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
fun HannunTag(
    label: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = LocalHannunPalette.current.primarySoft,
        contentColor = LocalHannunPalette.current.brandInk,
    ) {
        Text(label, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
fun HannunWordmark(modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = LocalHannunPalette.current.primary,
            contentColor = LocalHannunPalette.current.onPrimary,
        ) {
            Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.brand_korean_mark), fontFamily = HannunKorean, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        }
        val wordmark = stringResource(R.string.brand_wordmark)
        val dotColor = LocalHannunPalette.current.decorativeMint
        Text(
            buildAnnotatedString {
                append(wordmark)
                addStyle(SpanStyle(color = dotColor), wordmark.lastIndex, wordmark.length)
            },
            fontFamily = HannunLatin,
            fontSize = 23.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-1.5).sp,
        )
    }
}

@Composable
fun HannunArrow(
    modifier: Modifier = Modifier,
    back: Boolean = false,
    color: Color = LocalHannunPalette.current.onSurface,
) {
    Canvas(modifier.size(22.dp)) {
        val factor = size.width / 24f

        fun point(
            x: Float,
            y: Float,
        ) = Offset((if (back) 24f - x else x) * factor, y * factor)
        drawLine(color, point(5f, 12f), point(19f, 12f), strokeWidth = 1.7f * factor, cap = StrokeCap.Round)
        drawLine(color, point(13f, 6f), point(19f, 12f), strokeWidth = 1.7f * factor, cap = StrokeCap.Round)
        drawLine(color, point(13f, 18f), point(19f, 12f), strokeWidth = 1.7f * factor, cap = StrokeCap.Round)
    }
}

@Composable
fun HannunBackButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    IconButton(onClick, modifier = modifier.size(HannunSpacing.Touch).semantics { contentDescription = label }, enabled = enabled) {
        HannunArrow(back = true)
    }
}

@Composable
fun HannunProgress(
    known: Int,
    again: Int,
    total: Int,
    label: String,
    modifier: Modifier = Modifier,
) {
    require(known >= 0 && again >= 0 && total >= known + again)
    val palette = LocalHannunPalette.current
    Row(
        modifier.fillMaxWidth().height(8.dp).semantics {
            contentDescription = label
            progressBarRangeInfo = ProgressBarRangeInfo((known + again).toFloat(), 0f..maxOf(total, 1).toFloat())
        },
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        if (known > 0) Spacer(Modifier.weight(known.toFloat()).height(8.dp).background(palette.secondary, CircleShape))
        if (again > 0) Spacer(Modifier.weight(again.toFloat()).height(8.dp).background(palette.brandInk, CircleShape))
        if (total >
            known + again
        ) {
            Spacer(Modifier.weight((total - known - again).toFloat()).height(8.dp).background(palette.border, CircleShape))
        }
    }
}

@Composable
fun HannunToastHost(
    state: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    SnackbarHost(state, modifier) { data -> Snackbar(data, shape = RoundedCornerShape(HannunRadii.Control)) }
}

@Composable
fun HannunDialog(
    title: String,
    message: String,
    confirm: String,
    cancel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            HannunImmersiveDialog()
            Text(title)
        },
        text = { Text(message) },
        confirmButton = { HannunTextButton(confirm, onConfirm) },
        dismissButton = { HannunTextButton(cancel, onDismiss) },
        shape = RoundedCornerShape(24.dp),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HannunSheet(
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = HannunRadii.Sheet, topEnd = HannunRadii.Sheet),
    ) {
        HannunImmersiveDialog()
        content()
    }
}

/**
 * Korean source text: bundled Korean font and a ko locale for line breaking, plus a ko locale span in
 * the semantics text, which is what makes TalkBack switch to a Korean voice. [highlights] are UTF-16
 * ranges (end exclusive) drawn as decoded fragments.
 */
@Composable
fun HannunKoreanText(
    text: String,
    style: androidx.compose.ui.text.TextStyle,
    modifier: Modifier = Modifier,
    highlights: List<IntRange> = emptyList(),
) {
    val palette = LocalHannunPalette.current
    val annotated =
        buildAnnotatedString {
            append(text)
            addStyle(
                SpanStyle(
                    localeList =
                        androidx.compose.ui.text.intl
                            .LocaleList("ko"),
                ),
                0,
                text.length,
            )
            highlights.filter { it.first >= 0 && it.last < text.length && !it.isEmpty() }.forEach {
                addStyle(
                    SpanStyle(background = palette.studyTag, color = palette.onStudyTag, fontWeight = FontWeight.Bold),
                    it.first,
                    it.last + 1,
                )
            }
        }
    Text(
        annotated,
        modifier,
        style =
            style.copy(
                fontFamily = HannunKorean,
                localeList =
                    androidx.compose.ui.text.intl
                        .LocaleList("ko"),
            ),
    )
}
