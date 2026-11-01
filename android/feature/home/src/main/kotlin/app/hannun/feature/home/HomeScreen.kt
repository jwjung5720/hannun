package app.hannun.feature.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hannun.core.designsystem.HannunArrow
import app.hannun.core.designsystem.HannunButton
import app.hannun.core.designsystem.HannunChip
import app.hannun.core.designsystem.HannunIcon
import app.hannun.core.designsystem.HannunSpacing
import app.hannun.core.designsystem.HannunSymbol
import app.hannun.core.designsystem.HannunTextButton
import app.hannun.core.designsystem.HannunWordmark
import app.hannun.core.designsystem.LocalHannunPalette
import app.hannun.core.domain.model.Category
import app.hannun.core.domain.model.CategoryFilter
import app.hannun.core.domain.model.SessionMode
import app.hannun.core.domain.usecase.HomeSummary

@Composable
fun HomeScreen(
    state: HomeState,
    onIntent: (HomeIntent) -> Unit,
    onSettings: () -> Unit,
    onExplore: () -> Unit = {},
    /** Null hides the entry, e.g. in release builds where no challenge is published yet. */
    onChallenge: (() -> Unit)? = null,
    /** Null hides the entry, e.g. when no sign is installed to record. */
    onPassport: (() -> Unit)? = null,
    /** Null hides the entry when fewer than four signs are installed. */
    onGlance: (() -> Unit)? = null,
    onGallery: (() -> Unit)? = null,
) {
    val colors = LocalHannunPalette.current
    val enabled = !state.busy && !state.navigating
    Box(Modifier.fillMaxSize().background(colors.background), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = HannunSpacing.MaximumWidth).fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().height(HannunSpacing.Header).padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HannunWordmark()
                val settingsLabel = stringResource(R.string.home_settings)
                IconButton(
                    onSettings,
                    Modifier.size(HannunSpacing.Touch).semantics { contentDescription = settingsLabel },
                    enabled = enabled,
                ) {
                    HannunIcon(HannunSymbol.SETTINGS)
                }
            }
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
            ) {
                val error = state.error
                if (error != null) {
                    Surface(color = colors.primarySoft, shape = RoundedCornerShape(16.dp)) {
                        Column(Modifier.padding(16.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
                            Text(
                                stringResource(
                                    when (error) {
                                        HomeError.STORAGE -> R.string.home_storage_error
                                        HomeError.CONTENT -> R.string.home_content_error
                                        HomeError.EMPTY -> R.string.home_empty
                                        HomeError.UNAVAILABLE -> R.string.home_unavailable
                                    },
                                ),
                            )
                            HannunTextButton(
                                stringResource(if (state.summary == null) R.string.home_retry else R.string.home_dismiss),
                                { onIntent(if (state.summary == null) HomeIntent.Refresh else HomeIntent.ClearError) },
                                enabled = enabled,
                            )
                        }
                    }
                }
                val summary = state.summary
                if (summary == null) {
                    if (state.busy) {
                        CircularProgressIndicator()
                        Text(stringResource(R.string.home_loading))
                    }
                } else {
                    Greeting()
                    summary.resume?.let { view ->
                        Surface(color = colors.primarySoft, shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, colors.border)) {
                            Column(Modifier.padding(16.dp)) {
                                Text(stringResource(R.string.home_resume_title), style = MaterialTheme.typography.titleMedium)
                                Text(
                                    stringResource(
                                        R.string.home_resume_detail,
                                        categoryLabel(view.session.filter),
                                        view.completedCount,
                                        view.plannedCount,
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.muted,
                                )
                                Spacer(Modifier.height(12.dp))
                                HannunButton(
                                    stringResource(R.string.home_continue),
                                    { onIntent(HomeIntent.Resume) },
                                    Modifier.fillMaxWidth().testTag("home-primary"),
                                    enabled,
                                    true,
                                )
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                    }
                    if (summary.resume == null) {
                        Cover(state, summary, enabled, onIntent)
                    } else {
                        HannunTextButton(
                            stringResource(R.string.home_start),
                            { onIntent(HomeIntent.Start(summary.coverMode)) },
                            Modifier.fillMaxWidth().testTag("home-new-session"),
                            enabled && summary.practiceCount > 0,
                        )
                    }
                    Surface(
                        onClick = onExplore,
                        shape = RoundedCornerShape(20.dp),
                        color = colors.surface,
                        modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp),
                        enabled = enabled,
                    ) {
                        Row(
                            Modifier.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            HannunIcon(HannunSymbol.SEARCH)
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.home_explore), style = MaterialTheme.typography.titleMedium)
                                Text(
                                    stringResource(R.string.home_explore_detail),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.muted,
                                )
                            }
                            HannunIcon(HannunSymbol.OPEN)
                        }
                    }
                    onGallery?.let {
                        FeatureEntry(
                            stringResource(R.string.home_gallery_mark),
                            stringResource(R.string.home_gallery),
                            stringResource(R.string.home_gallery_detail),
                            it,
                            enabled,
                            "home-gallery",
                        )
                    }
                    onGlance?.let {
                        FeatureEntry(
                            stringResource(R.string.home_glance_mark),
                            stringResource(R.string.home_glance),
                            stringResource(R.string.home_glance_detail),
                            it,
                            enabled,
                            "home-glance",
                        )
                    }
                    onChallenge?.let {
                        FeatureEntry(
                            stringResource(R.string.home_challenge_mark),
                            stringResource(R.string.home_challenge),
                            stringResource(R.string.home_challenge_detail),
                            it,
                            enabled,
                            "home-challenge",
                        )
                    }
                    onPassport?.let {
                        FeatureEntry(
                            stringResource(R.string.home_passport_mark),
                            stringResource(R.string.home_passport),
                            stringResource(R.string.home_passport_detail),
                            it,
                            enabled,
                            "home-passport",
                        )
                    }
                    Text(
                        stringResource(R.string.home_collections),
                        Modifier.padding(top = 26.dp, bottom = 8.dp).semantics { heading() },
                        style = MaterialTheme.typography.labelLarge,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val filters =
                            listOf(CategoryFilter.All) +
                                Category.entries.filter { it != Category.SIGHTS || it in summary.availableCategories }.map {
                                    CategoryFilter
                                        .Only(
                                            it,
                                        )
                                }
                        filters.forEach { filter ->
                            HannunChip(categoryLabel(filter), state.category == filter, {
                                onIntent(HomeIntent.SelectCategory(filter))
                            }, enabled = enabled)
                        }
                    }
                    ReviewCard(summary, enabled, onIntent)
                    Progress(summary)
                    Row(
                        Modifier.padding(top = 24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        HomeIcon(HomeSymbol.WIFI, Modifier.size(16.dp), colors.muted)
                        Text(
                            stringResource(R.string.home_offline),
                            color = colors.muted,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        )
                    }
                }
            }
        }
    }
    if (state.pendingMode != null) {
        AlertDialog(
            onDismissRequest = { if (enabled) onIntent(HomeIntent.DismissConfirmation) },
            title = {
                app.hannun.core.designsystem
                    .HannunImmersiveDialog()
                Text(stringResource(R.string.home_confirm_title))
            },
            text = { Text(stringResource(R.string.home_confirm_body), Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = {
                Column(Modifier.fillMaxWidth()) {
                    HannunButton(
                        stringResource(R.string.home_resume_previous),
                        { onIntent(HomeIntent.Resume) },
                        Modifier.fillMaxWidth(),
                        enabled,
                    )
                    HannunTextButton(
                        stringResource(R.string.home_start_new),
                        { onIntent(HomeIntent.ConfirmNew) },
                        Modifier.fillMaxWidth(),
                        enabled,
                    )
                    HannunTextButton(
                        stringResource(R.string.home_cancel),
                        { onIntent(HomeIntent.DismissConfirmation) },
                        Modifier.fillMaxWidth(),
                        enabled,
                    )
                }
            },
        )
    }
}

/** A Korean glyph badge (like the brand mark) keeps these entries distinct from the tab icons. */
@Composable
private fun FeatureEntry(
    mark: String,
    title: String,
    detail: String,
    onClick: () -> Unit,
    enabled: Boolean,
    tag: String,
) {
    val colors = LocalHannunPalette.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = colors.surface,
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).testTag(tag),
        enabled = enabled,
    ) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Surface(shape = RoundedCornerShape(10.dp), color = colors.primarySoft, contentColor = colors.brandInk) {
                Box(Modifier.size(32.dp).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
                    app.hannun.core.designsystem
                        .HannunKoreanText(mark, MaterialTheme.typography.titleMedium)
                }
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = colors.muted)
            }
            HannunIcon(HannunSymbol.OPEN)
        }
    }
}

@Composable
private fun Greeting() {
    val colors = LocalHannunPalette.current
    val japanese =
        MaterialTheme.typography.bodyMedium.localeList
            ?.get(0)
            ?.language == "ja"
    Column(Modifier.padding(top = 4.dp, bottom = 16.dp)) {
        Text(
            stringResource(R.string.home_overline),
            color = colors.muted,
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = if (japanese) 0.sp else 1.5.sp),
        )
        Text(
            stringResource(R.string.home_title),
            Modifier.padding(vertical = 10.dp).semantics { heading() },
            style = MaterialTheme.typography.displaySmall.copy(fontSize = 32.sp, lineHeight = if (japanese) 51.2.sp else 38.sp),
        )
        Text(stringResource(R.string.home_subtitle), style = MaterialTheme.typography.bodyMedium, color = colors.muted)
    }
}

@Composable
private fun Cover(
    state: HomeState,
    summary: HomeSummary,
    enabled: Boolean,
    onIntent: (HomeIntent) -> Unit,
) {
    val colors = LocalHannunPalette.current
    Surface(shape = RoundedCornerShape(20.dp), color = colors.surface, border = BorderStroke(1.dp, colors.border)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(categoryLabel(state.category), style = MaterialTheme.typography.labelMedium, color = colors.brandInk)
                    Text(
                        stringResource(
                            if (summary.practiceCount ==
                                0
                            ) {
                                R.string.home_empty
                            } else if (summary.todayCount >
                                0
                            ) {
                                R.string.home_cover_start
                            } else {
                                R.string.home_cover_practice
                            },
                        ),
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    val count = if (summary.todayCount > 0) summary.todayCount else summary.practiceCount
                    Text(
                        pluralStringResource(R.plurals.home_sign_count, count, count),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.muted,
                    )
                }
                Image(
                    painterResource(R.drawable.home_cover),
                    stringResource(R.string.home_photo_alt),
                    Modifier.size(80.dp).clip(RoundedCornerShape(16.dp)),
                    contentScale = ContentScale.Crop,
                )
            }
            if (summary.practiceCount ==
                0
            ) {
                Text(stringResource(R.string.home_choose_another), color = colors.muted, style = MaterialTheme.typography.bodySmall)
            }
            HannunButton(
                stringResource(if (summary.todayCount > 0) R.string.home_start else R.string.home_practice),
                { onIntent(HomeIntent.Start(summary.coverMode)) },
                Modifier.fillMaxWidth().testTag("home-primary"),
                enabled && summary.practiceCount > 0,
                trailingArrow = true,
            )
        }
    }
}

@Composable
private fun ReviewCard(
    summary: HomeSummary,
    enabled: Boolean,
    onIntent: (HomeIntent) -> Unit,
) {
    val colors = LocalHannunPalette.current
    Surface(Modifier.padding(top = 4.dp, bottom = 16.dp), shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, colors.border)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                Modifier.size(44.dp).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                HomeIcon(HomeSymbol.BOOK, color = colors.secondary)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    if (summary.reviewDue > 0) {
                        pluralStringResource(R.plurals.home_review_count, summary.reviewDue, summary.reviewDue)
                    } else {
                        stringResource(R.string.home_no_reviews)
                    },
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    stringResource(if (summary.reviewDue > 0) R.string.home_review_hint else R.string.home_no_review_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.muted,
                )
            }
            if (summary.reviewDue > 0) {
                val label = stringResource(R.string.home_review_action, summary.reviewDue)
                IconButton(
                    { onIntent(HomeIntent.Start(SessionMode.REVIEW)) },
                    Modifier.size(48.dp).semantics { contentDescription = label },
                    enabled,
                ) {
                    HannunArrow()
                }
            }
        }
    }
}

@Composable
private fun Progress(summary: HomeSummary) {
    val colors = LocalHannunPalette.current
    Column(Modifier.padding(top = 18.dp)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.home_progress), style = MaterialTheme.typography.labelMedium)
            Text(
                stringResource(R.string.home_progress_count, summary.explored, summary.total),
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted,
            )
        }
        val label = stringResource(R.string.home_progress_accessibility, summary.explored, summary.total)
        Canvas(
            Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(summary.explored.toFloat(), 0f..maxOf(summary.total, 1).toFloat())
            },
        ) {
            drawRect(colors.surfaceLow)
            if (summary.total > 0 && summary.explored > 0) {
                drawRect(
                    Brush.horizontalGradient(listOf(colors.decorativeMint, colors.primary)),
                    size = size.copy(width = size.width * summary.explored / summary.total),
                )
            }
        }
    }
}

@Composable
internal fun categoryLabel(filter: CategoryFilter): String =
    stringResource(
        when (filter) {
            CategoryFilter.All -> R.string.home_all
            is CategoryFilter.Only ->
                when (filter.category) {
                    Category.DAILY -> R.string.home_daily
                    Category.TRANSPORT -> R.string.home_transport
                    Category.SHOPPING -> R.string.home_shopping
                    Category.FOOD -> R.string.home_food
                    Category.SIGHTS -> R.string.home_sights
                }
        },
    )

private enum class HomeSymbol { SETTINGS, BOOK, WIFI }

@Composable
private fun HomeIcon(
    symbol: HomeSymbol,
    modifier: Modifier = Modifier.size(22.dp),
    color: Color = LocalHannunPalette.current.onSurface,
) {
    Canvas(modifier) {
        val scale = size.width / 24f

        fun line(
            x1: Float,
            y1: Float,
            x2: Float,
            y2: Float,
        ) = drawLine(
            color,
            Offset(x1 * scale, y1 * scale),
            Offset(x2 * scale, y2 * scale),
            1.7f * scale,
            StrokeCap.Round,
        )
        when (symbol) {
            HomeSymbol.SETTINGS -> {
                listOf(4f to 10f, 12f to 16f, 20f to 6f).forEach { (x, y) ->
                    line(x, 3f, x, 21f)
                    line(x - 3f, y, x + 3f, y)
                }
            }
            HomeSymbol.BOOK -> {
                val path =
                    Path().apply {
                        moveTo(12f * scale, 6f * scale)
                        cubicTo(9f * scale, 4f * scale, 6f * scale, 4f * scale, 3f * scale, 5f * scale)
                        lineTo(3f * scale, 20f * scale)
                        cubicTo(6f * scale, 19f * scale, 9f * scale, 19f * scale, 12f * scale, 21f * scale)
                        cubicTo(15f * scale, 19f * scale, 18f * scale, 19f * scale, 21f * scale, 20f * scale)
                        lineTo(21f * scale, 5f * scale)
                        cubicTo(18f * scale, 4f * scale, 15f * scale, 4f * scale, 12f * scale, 6f * scale)
                    }
                drawPath(path, color, style = Stroke(1.7f * scale))
                line(12f, 6f, 12f, 21f)
            }
            HomeSymbol.WIFI -> {
                listOf(4f to 9f, 7f to 12f, 10f to 15f).forEach { (x, y) ->
                    val path =
                        Path().apply {
                            moveTo(x * scale, y * scale)
                            quadraticTo(12f * scale, (y - 6f + x / 2f) * scale, (24f - x) * scale, y * scale)
                        }
                    drawPath(path, color, style = Stroke(1.7f * scale, cap = StrokeCap.Round))
                }
                drawCircle(color, scale, Offset(12f * scale, 18f * scale))
            }
        }
    }
}
