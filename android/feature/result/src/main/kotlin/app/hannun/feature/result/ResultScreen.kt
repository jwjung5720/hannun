package app.hannun.feature.result

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hannun.core.designsystem.HannunButton
import app.hannun.core.designsystem.HannunSpacing
import app.hannun.core.designsystem.HannunTextButton
import app.hannun.core.designsystem.HannunWordmark
import app.hannun.core.designsystem.LocalHannunPalette
import app.hannun.core.domain.model.SessionMode

@Composable
fun ResultScreen(
    state: ResultState,
    onIntent: (ResultIntent) -> Unit,
) {
    val palette = LocalHannunPalette.current
    val japanese =
        MaterialTheme.typography.bodyMedium.localeList
            ?.get(0)
            ?.language == "ja"
    val enabled = !state.busy && !state.navigating
    BackHandler { if (enabled) onIntent(ResultIntent.Home) }
    Box(Modifier.fillMaxSize().background(palette.background), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = HannunSpacing.MaximumWidth).fillMaxSize().testTag("result-screen")) {
            Row(
                Modifier.fillMaxWidth().height(HannunSpacing.Header).padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HannunWordmark()
                Text(stringResource(R.string.result_complete), style = MaterialTheme.typography.labelSmall, color = palette.muted)
            }
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
            ) {
                if (state.error != null) {
                    Text(
                        stringResource(
                            when (state.error) {
                                ResultUiError.STORAGE -> R.string.result_storage_error
                                ResultUiError.CONTENT -> R.string.result_content_error
                                ResultUiError.UNAVAILABLE -> R.string.result_unavailable
                            },
                        ),
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        color = palette.error,
                    )
                    HannunTextButton(stringResource(R.string.result_retry), { onIntent(ResultIntent.Retry) }, enabled = enabled)
                }
                val summary = state.summary
                if (summary == null) {
                    if (state.busy) CircularProgressIndicator()
                } else {
                    val view = summary.view
                    Column(Modifier.padding(top = 4.dp, bottom = 20.dp)) {
                        Text(
                            stringResource(R.string.result_today),
                            style =
                                MaterialTheme.typography.labelSmall.copy(
                                    lineHeight = if (japanese) 16.sp else 15.sp,
                                    letterSpacing = if (japanese) 0.sp else 1.4.sp,
                                ),
                            color = palette.brandInk,
                        )
                        Text(
                            stringResource(R.string.result_count, view.completedCount),
                            Modifier
                                .height(
                                    with(LocalDensity.current) {
                                        61.6.sp.toDp()
                                    },
                                ).wrapContentHeight(unbounded = true)
                                .testTag("result-count"),
                            style =
                                MaterialTheme.typography.displayLarge.copy(
                                    fontSize = 56.sp,
                                    lineHeight = 61.6.sp,
                                    letterSpacing = if (japanese) 0.sp else (-3).sp,
                                    lineHeightStyle =
                                        LineHeightStyle(
                                            LineHeightStyle.Alignment.Center,
                                            LineHeightStyle.Trim.None,
                                            LineHeightStyle.Mode.Fixed,
                                        ),
                                ),
                            color = palette.primary,
                        )
                        Text(
                            stringResource(R.string.result_reviewed),
                            style =
                                MaterialTheme.typography.labelSmall.copy(
                                    lineHeight = if (japanese) 16.sp else 15.sp,
                                    letterSpacing = if (japanese) 0.sp else 1.4.sp,
                                ),
                            color = palette.brandInk,
                        )
                    }
                    Text(
                        stringResource(R.string.result_title),
                        Modifier.testTag("result-title"),
                        style =
                            MaterialTheme.typography.headlineLarge.copy(
                                fontSize = 32.sp,
                                lineHeight = if (japanese) 51.2.sp else 35.2.sp,
                                letterSpacing = if (japanese) 0.sp else (-1.08).sp,
                                lineHeightStyle =
                                    LineHeightStyle(
                                        LineHeightStyle.Alignment.Center,
                                        LineHeightStyle.Trim.None,
                                        LineHeightStyle.Mode.Fixed,
                                    ),
                            ),
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        pluralStringResource(R.plurals.result_explored, view.completedCount, view.completedCount),
                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = if (japanese) 22.4.sp else 21.sp),
                        color = palette.muted,
                    )
                    Spacer(Modifier.height(24.dp))
                    Surface(shape = RoundedCornerShape(20.dp), color = palette.surface, border = BorderStroke(1.dp, palette.border)) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp)) {
                            ResultStat(stringResource(R.string.result_known), view.gotItCount, true)
                            HorizontalDivider(color = palette.border)
                            ResultStat(stringResource(R.string.result_again), view.againCount, false)
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                    Surface(shape = RoundedCornerShape(16.dp), color = palette.resultNote, contentColor = palette.onResultNote) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
                            Text(
                                if (view.againCount >
                                    0
                                ) {
                                    pluralStringResource(R.plurals.result_revisit, view.againCount, view.againCount)
                                } else {
                                    stringResource(R.string.result_scheduled)
                                },
                                style = MaterialTheme.typography.bodySmall.copy(lineHeight = if (japanese) 19.2.sp else 18.sp),
                            )
                            Text(
                                stringResource(R.string.result_familiar),
                                style = MaterialTheme.typography.bodySmall.copy(lineHeight = if (japanese) 19.2.sp else 18.sp),
                            )
                        }
                    }
                    if (view.skippedCount > 0) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            pluralStringResource(R.plurals.result_skipped, view.skippedCount, view.skippedCount),
                            color = palette.muted,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Spacer(Modifier.height(24.dp))
                    if (summary.missedCardIds.isNotEmpty()) {
                        HannunButton(stringResource(R.string.result_missed, summary.missedCardIds.size), {
                            onIntent(ResultIntent.PracticeMissed)
                        }, Modifier.fillMaxWidth(), enabled, trailingArrow = true)
                        Spacer(Modifier.height(10.dp))
                    }
                    if (summary.nextCount > 0) {
                        HannunButton(
                            stringResource(
                                if (view.session.mode ==
                                    SessionMode.PRACTICE
                                ) {
                                    R.string.result_practice
                                } else {
                                    R.string.result_next
                                },
                            ),
                            { onIntent(ResultIntent.Next) },
                            Modifier.fillMaxWidth(),
                            enabled,
                            trailingArrow = true,
                            prominent = summary.missedCardIds.isEmpty(),
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                }
                if ((summary?.nextCount ?: 0) > 0) {
                    OutlinedButton(
                        { onIntent(ResultIntent.Home) },
                        Modifier.fillMaxWidth().heightIn(min = HannunSpacing.Button),
                        enabled = enabled,
                    ) {
                        Text(stringResource(R.string.result_home))
                    }
                } else {
                    HannunButton(
                        stringResource(R.string.result_home),
                        { onIntent(ResultIntent.Home) },
                        Modifier.fillMaxWidth(),
                        enabled,
                        trailingArrow = true,
                        prominent = summary?.missedCardIds?.isEmpty() != false,
                    )
                }
                if (summary != null) {
                    HannunTextButton(
                        stringResource(R.string.result_undo),
                        { onIntent(ResultIntent.Undo) },
                        Modifier.fillMaxWidth(),
                        enabled && summary.view.session.undoableEventId != null,
                    )
                }
            }
        }
    }
}

@Composable
private fun ResultStat(
    label: String,
    count: Int,
    known: Boolean,
) {
    val palette = LocalHannunPalette.current
    Row(
        Modifier.fillMaxWidth().padding(vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(
            stringResource(R.string.result_stat_count, count),
            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 28.sp, fontWeight = FontWeight.ExtraBold),
            color = if (known) palette.resultKnown else palette.resultAgain,
        )
    }
}
