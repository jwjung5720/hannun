package app.hannun.feature.glance

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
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
import app.hannun.core.designsystem.HannunKoreanText
import app.hannun.core.designsystem.HannunRadii
import app.hannun.core.designsystem.HannunSpacing
import app.hannun.core.designsystem.HannunTextButton
import app.hannun.core.designsystem.LocalHannunPalette
import app.hannun.core.domain.model.GlanceSessionStat
import app.hannun.core.domain.model.GlanceTrial
import kotlinx.coroutines.delay

/** Loads a sign image; failure never substitutes text into photo-training records. */
typealias GlanceImage = @Composable (
    image: String,
    description: String,
    onLoaded: () -> Unit,
    onFailed: () -> Unit,
    modifier: Modifier,
) -> Unit

const val GLANCE_FIXATION_MS = 600L

@Composable
fun GlanceScreen(
    state: GlanceState,
    onIntent: (GlanceIntent) -> Unit,
    onExit: () -> Unit,
    image: GlanceImage,
) {
    val palette = LocalHannunPalette.current
    BackHandler(onBack = onExit)
    Box(Modifier.fillMaxSize().background(palette.background), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = HannunSpacing.MaximumWidth).fillMaxSize().testTag("glance-screen")) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = HannunSpacing.Header).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HannunBackButton(stringResource(R.string.glance_back), onExit)
                Text(
                    stringResource(R.string.glance_title),
                    Modifier.weight(1f).padding(start = 8.dp).semantics { heading() },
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
                state.error?.let { error ->
                    Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                        Text(
                            stringResource(
                                if (error ==
                                    GlanceError.STORAGE
                                ) {
                                    R.string.glance_storage_error
                                } else {
                                    R.string.glance_content_error
                                },
                            ),
                            color = palette.error,
                        )
                        if (state.canRetry) {
                            HannunTextButton(stringResource(R.string.glance_retry), { onIntent(GlanceIntent.Retry) }, enabled = !state.busy)
                        }
                    }
                }
                val round = state.round
                when {
                    state.loading -> CircularProgressIndicator()
                    state.phase == GlancePhase.SUMMARY && state.summary != null -> Summary(state.summary, state.sessions, onIntent, onExit)
                    round != null && state.phase != GlancePhase.INTRO -> Round(state, round, onIntent, image)
                    else -> Intro(state, onIntent)
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.Intro(
    state: GlanceState,
    onIntent: (GlanceIntent) -> Unit,
) {
    val palette = LocalHannunPalette.current
    Text(stringResource(R.string.glance_intro), style = MaterialTheme.typography.bodyLarge)
    Text(stringResource(R.string.glance_visual_note), style = MaterialTheme.typography.bodySmall, color = palette.muted)
    if (state.available) {
        HannunButton(stringResource(R.string.glance_start), {
            onIntent(GlanceIntent.Start)
        }, Modifier.fillMaxWidth(), !state.busy && state.error == null, trailingArrow = true)
    } else {
        Text(stringResource(R.string.glance_unavailable), style = MaterialTheme.typography.bodyLarge)
    }
    Progress(state.sessions)
}

@Composable
private fun Progress(sessions: List<GlanceSessionStat>) {
    val palette = LocalHannunPalette.current
    Text(stringResource(R.string.glance_progress_title), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
    if (sessions.isEmpty()) {
        Text(stringResource(R.string.glance_progress_empty), style = MaterialTheme.typography.bodyMedium, color = palette.muted)
        return
    }
    val summary = stringResource(R.string.glance_progress_summary, sessions.first().meanExposureMs, sessions.last().meanExposureMs)
    Text(summary, style = MaterialTheme.typography.bodyMedium)
    val recent = sessions.takeLast(MAX_POINTS)
    val line = palette.primary
    val grid = palette.border
    // The text above carries the same information for screen readers.
    Canvas(Modifier.fillMaxWidth().height(120.dp).semantics { contentDescription = summary }) {
        val top = GlanceTrial.GLANCE_MAX_MS.toFloat()
        drawLine(grid, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 2f)
        val step = if (recent.size > 1) size.width / (recent.size - 1) else 0f
        val points =
            recent.mapIndexed { i, stat ->
                Offset(
                    if (recent.size >
                        1
                    ) {
                        i * step
                    } else {
                        size.width / 2
                    },
                    size.height * (stat.meanExposureMs / top),
                )
            }
        points.zipWithNext().forEach { (a, b) -> drawLine(line, a, b, strokeWidth = 6f) }
        points.forEach { drawCircle(line, radius = 8f, center = it) }
    }
}

@Composable
private fun ColumnScope.Round(
    state: GlanceState,
    round: GlanceRound,
    onIntent: (GlanceIntent) -> Unit,
    image: GlanceImage,
) {
    val palette = LocalHannunPalette.current
    Text(
        stringResource(R.string.glance_round, round.index + 1, round.total) + " · " +
            stringResource(R.string.glance_exposure, round.exposureMs),
        style = MaterialTheme.typography.labelMedium,
        color = palette.muted,
    )
    Stimulus(state.phase, round, onIntent, image)
    when (state.phase) {
        GlancePhase.CHOOSING -> {
            Text(stringResource(R.string.glance_question), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
            state.choices.forEach { choice ->
                Surface(
                    onClick = { onIntent(GlanceIntent.Choose(choice.id)) },
                    enabled = !state.busy && state.error == null,
                    shape = RoundedCornerShape(HannunRadii.Control),
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth().heightIn(min = HannunSpacing.Button),
                ) {
                    Text(
                        choice.meaning,
                        Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                        style = MaterialTheme.typography.bodyLarge.copy(localeList = LocaleList(choice.language.tag)),
                    )
                }
            }
        }
        GlancePhase.FEEDBACK -> state.verdict?.let { verdict -> Feedback(verdict, round, onIntent) }
        else -> Unit
    }
}

/**
 * LOADING loads the image invisibly; after loading, a fixation cross shows, then SHOWING reveals
 * the image for an exposure estimated on frame timestamps, and a pattern mask covers it.
 */
@Composable
private fun Stimulus(
    phase: GlancePhase,
    round: GlanceRound,
    onIntent: (GlanceIntent) -> Unit,
    image: GlanceImage,
) {
    val palette = LocalHannunPalette.current
    var loaded by remember(round.index) { mutableStateOf(false) }
    var failed by remember(round.index) { mutableStateOf(false) }
    var reload by remember(round.index) { mutableStateOf(0) }
    LaunchedEffect(round.index, loaded, failed, phase) {
        if (loaded && !failed && phase == GlancePhase.LOADING) {
            delay(GLANCE_FIXATION_MS)
            onIntent(GlanceIntent.Shown)
        }
    }
    LaunchedEffect(round.index, reload, loaded, failed, phase) {
        if (phase == GlancePhase.LOADING && !loaded && !failed) {
            delay(IMAGE_TIMEOUT_MS)
            failed = true
        }
    }
    LaunchedEffect(round.index, phase) {
        if (phase != GlancePhase.SHOWING) return@LaunchedEffect
        val start = withFrameNanos { it }
        var now = start
        while (now - start < round.exposureMs * NANOS_PER_MS) now = withFrameNanos { it }
        onIntent(GlanceIntent.Hidden(((now - start) / NANOS_PER_MS).toInt()))
    }
    val visible = phase == GlancePhase.SHOWING || phase == GlancePhase.FEEDBACK
    val label = stringResource(R.string.glance_sign_label)
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(4f / 3f)
            .clip(RoundedCornerShape(HannunRadii.Card))
            .background(palette.surfaceLow),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = if (visible) 1f else 0f }, contentAlignment = Alignment.Center) {
            if (!failed) {
                key(reload) {
                    val request = reload
                    image(round.stimulus.image, label, {
                        if (reload == request) loaded = true
                    }, {
                        if (reload == request) {
                            loaded = false
                            failed = true
                        }
                    }, Modifier.fillMaxSize())
                }
            }
        }
        when (phase) {
            GlancePhase.LOADING ->
                if (loaded && !failed) {
                    Canvas(Modifier.height(32.dp).aspectRatio(1f)) {
                        drawLine(palette.muted, Offset(center.x, 0f), Offset(center.x, size.height), strokeWidth = 2.dp.toPx())
                        drawLine(palette.muted, Offset(0f, center.y), Offset(size.width, center.y), strokeWidth = 2.dp.toPx())
                    }
                }
            GlancePhase.CHOOSING -> Mask()
            GlancePhase.PAUSED -> Text(stringResource(R.string.glance_ready), color = palette.muted)
            else -> Unit
        }
        if (phase == GlancePhase.LOADING && !loaded && !failed) {
            Text(stringResource(R.string.glance_ready), color = palette.muted)
        }
    }
    // Keep recovery actions in the scrolling body, outside the photo's fixed and clipped bounds.
    if (phase == GlancePhase.LOADING && failed) {
        Column(
            Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.glance_image_error), color = palette.error)
            HannunTextButton(stringResource(R.string.glance_retry), {
                reload++
                loaded = false
                failed = false
            })
        }
    }
}

/** Backward mask: a dense pattern so the sign leaves no afterimage to read from. */
@Composable
private fun Mask() {
    val palette = LocalHannunPalette.current
    Canvas(Modifier.fillMaxSize().testTag("glance-mask")) {
        drawRect(palette.zoomSurface)
        val gap = 14f
        var x = -size.height
        while (x < size.width) {
            drawLine(palette.zoomOutline, Offset(x, 0f), Offset(x + size.height, size.height), strokeWidth = 5f)
            drawLine(palette.zoomOutline, Offset(x + size.height, 0f), Offset(x, size.height), strokeWidth = 3f)
            x += gap
        }
    }
}

@Composable
private fun Feedback(
    verdict: GlanceVerdict,
    round: GlanceRound,
    onIntent: (GlanceIntent) -> Unit,
) {
    val palette = LocalHannunPalette.current
    Surface(
        color = if (verdict.correct) palette.ratingKnown else palette.ratingAgain,
        contentColor = if (verdict.correct) palette.onRatingKnown else palette.onRatingAgain,
        shape = RoundedCornerShape(HannunRadii.Control),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                stringResource(if (verdict.correct) R.string.glance_correct else R.string.glance_incorrect),
                style = MaterialTheme.typography.titleMedium,
            )
            HannunKoreanText(verdict.korean, MaterialTheme.typography.headlineSmall)
            Text(verdict.meaning, style = MaterialTheme.typography.bodyLarge.copy(localeList = LocaleList(verdict.language.tag)))
            Text(stringResource(R.string.glance_seen_for, verdict.shownMs), style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.glance_next_time, verdict.nextExposureMs), style = MaterialTheme.typography.bodySmall)
        }
    }
    val last = round.index == round.total - 1
    HannunButton(
        stringResource(if (last) R.string.glance_finish else R.string.glance_next),
        { onIntent(GlanceIntent.Next) },
        Modifier.fillMaxWidth(),
        trailingArrow = true,
    )
}

@Composable
private fun ColumnScope.Summary(
    summary: GlanceSummary,
    sessions: List<GlanceSessionStat>,
    onIntent: (GlanceIntent) -> Unit,
    onExit: () -> Unit,
) {
    val palette = LocalHannunPalette.current
    Text(stringResource(R.string.glance_summary_title), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
    Text(
        stringResource(R.string.glance_summary_score, summary.correct, summary.total),
        style = MaterialTheme.typography.titleLarge,
        color = palette.primary,
    )
    Text(stringResource(R.string.glance_summary_change, summary.beforeMs, summary.afterMs), style = MaterialTheme.typography.bodyLarge)
    Text(stringResource(R.string.glance_summary_note), style = MaterialTheme.typography.bodySmall, color = palette.muted)
    Progress(sessions)
    HannunButton(stringResource(R.string.glance_again), {
        onIntent(GlanceIntent.Restart)
        onIntent(GlanceIntent.Start)
    }, Modifier.fillMaxWidth(), trailingArrow = true)
    HannunButton(stringResource(R.string.glance_home), onExit, Modifier.fillMaxWidth(), prominent = false)
}

private const val NANOS_PER_MS = 1_000_000L
private const val MAX_POINTS = 12
private const val IMAGE_TIMEOUT_MS = 10_000L
