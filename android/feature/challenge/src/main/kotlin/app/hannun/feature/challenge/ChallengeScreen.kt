package app.hannun.feature.challenge

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hannun.core.designsystem.HannunBackButton
import app.hannun.core.designsystem.HannunButton
import app.hannun.core.designsystem.HannunDraftBadge
import app.hannun.core.designsystem.HannunKorean
import app.hannun.core.designsystem.HannunRadii
import app.hannun.core.designsystem.HannunSpacing
import app.hannun.core.designsystem.HannunTag
import app.hannun.core.designsystem.HannunTextButton
import app.hannun.core.designsystem.LocalHannunPalette
import app.hannun.core.domain.model.ChallengeKind

@Composable
fun ChallengeScreen(
    state: ChallengeState,
    onIntent: (ChallengeIntent) -> Unit,
    onExit: () -> Unit,
) {
    val palette = LocalHannunPalette.current
    val inChallenge = state.activity != null || state.summary != null
    val back = {
        if (!state.busy) {
            if (inChallenge) {
                onIntent(ChallengeIntent.Lessons)
            } else {
                onExit()
            }
        }
    }
    BackHandler(onBack = back)
    Box(Modifier.fillMaxSize().background(palette.background), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = HannunSpacing.MaximumWidth).fillMaxSize().testTag("challenge-screen")) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = HannunSpacing.Header).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HannunBackButton(stringResource(R.string.challenge_back), back, enabled = !state.busy)
                Text(
                    stringResource(R.string.challenge_title),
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
                state.error?.let { ErrorBanner(it, state.canRetry, !state.busy) { onIntent(ChallengeIntent.Retry) } }
                val activity = state.activity
                val summary = state.summary
                when {
                    activity != null -> ActivityContent(activity, state.locked, onIntent)
                    summary != null -> SummaryContent(summary, !state.busy, onIntent, onExit)
                    state.loading ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator()
                            Text(stringResource(R.string.challenge_loading))
                        }
                    else -> LessonList(state, onIntent)
                }
            }
        }
    }
}

@Composable
private fun ErrorBanner(
    error: ChallengeUiError,
    canRetry: Boolean,
    enabled: Boolean,
    onRetry: () -> Unit,
) {
    val palette = LocalHannunPalette.current
    Surface(color = palette.primarySoft, shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
            Text(
                stringResource(
                    when (error) {
                        ChallengeUiError.STORAGE -> R.string.challenge_storage_error
                        ChallengeUiError.CONTENT -> R.string.challenge_content_error
                        ChallengeUiError.UNAVAILABLE -> R.string.challenge_unavailable
                        ChallengeUiError.MISSING -> R.string.challenge_missing
                    },
                ),
                color = palette.error,
                style = MaterialTheme.typography.bodyMedium,
            )
            if (canRetry) HannunTextButton(stringResource(R.string.challenge_retry), onRetry, enabled = enabled)
        }
    }
}

@Composable
private fun lessonTitle(id: String): String =
    stringResource(
        when (id) {
            "permission" -> R.string.challenge_lesson_permission
            "exclusive" -> R.string.challenge_lesson_exclusive
            "payment" -> R.string.challenge_lesson_payment
            else -> R.string.challenge_lesson_other
        },
    )

@Composable
private fun LessonList(
    state: ChallengeState,
    onIntent: (ChallengeIntent) -> Unit,
) {
    val palette = LocalHannunPalette.current
    // A failed save on this list keeps its exact request; only retrying it may continue.
    val enabled = !state.locked
    Text(stringResource(R.string.challenge_intro), style = MaterialTheme.typography.bodyMedium, color = palette.muted)
    state.resume?.let { resume ->
        Surface(color = palette.primarySoft, shape = RoundedCornerShape(HannunRadii.Card), border = BorderStroke(1.dp, palette.border)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.challenge_resume_title), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.challenge_resume_detail, lessonTitle(resume.lessonId), resume.position + 1, resume.total),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                )
                HannunButton(
                    stringResource(R.string.challenge_continue),
                    { onIntent(ChallengeIntent.Resume) },
                    Modifier.fillMaxWidth(),
                    enabled,
                    trailingArrow = true,
                )
            }
        }
    }
    if (state.lessons.isEmpty()) {
        Text(stringResource(R.string.challenge_empty), style = MaterialTheme.typography.bodyLarge)
    }
    state.lessons.forEach { lesson ->
        Surface(color = palette.surface, shape = RoundedCornerShape(HannunRadii.Card), border = BorderStroke(1.dp, palette.border)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(lessonTitle(lesson.id), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                    HannunDraftBadge(lesson.draft)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    lesson.terms.forEach { term ->
                        Surface(shape = RoundedCornerShape(10.dp), color = palette.surfaceLow) {
                            KoreanText(
                                term,
                                emptyList(),
                                MaterialTheme.typography.titleMedium,
                                Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
                Text(
                    pluralStringResource(R.plurals.challenge_lesson_questions, lesson.scoredCount, lesson.scoredCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                )
                HannunButton(
                    stringResource(R.string.challenge_start),
                    { onIntent(ChallengeIntent.Start(lesson.id)) },
                    Modifier.fillMaxWidth(),
                    enabled,
                )
            }
        }
    }
}

@Composable
private fun ActivityContent(
    activity: ChallengeActivityUi,
    locked: Boolean,
    onIntent: (ChallengeIntent) -> Unit,
) {
    val palette = LocalHannunPalette.current
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        HannunTag(
            stringResource(
                when (activity.kind) {
                    ChallengeKind.EXPLAIN -> R.string.challenge_kind_explain
                    ChallengeKind.COMPARE -> R.string.challenge_kind_compare
                    ChallengeKind.ACTION -> R.string.challenge_kind_action
                },
            ),
        )
        HannunDraftBadge(activity.draft)
        // Kept out of the header so the title never shares its width and splits mid-word at large text sizes.
        Text(
            stringResource(R.string.challenge_step, activity.index + 1, activity.total),
            style = MaterialTheme.typography.labelSmall,
            color = palette.muted,
        )
        if (activity.fellBack) {
            Text(stringResource(R.string.challenge_fallback), style = MaterialTheme.typography.labelSmall, color = palette.muted)
        }
    }
    val translated = MaterialTheme.typography.headlineSmall.copy(localeList = LocaleList(activity.language.tag))
    Text(activity.question, Modifier.semantics { heading() }, style = translated)
    activity.signs.forEach { sign ->
        Surface(color = palette.surface, shape = RoundedCornerShape(HannunRadii.Control), border = BorderStroke(1.dp, palette.border)) {
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.challenge_sign), style = MaterialTheme.typography.labelSmall, color = palette.muted)
                KoreanText(sign.korean, sign.highlights, MaterialTheme.typography.headlineMedium.copy(fontSize = 30.sp, lineHeight = 40.sp))
            }
        }
    }
    activity.explanation?.let {
        Text(it, style = MaterialTheme.typography.bodyLarge.copy(localeList = LocaleList(activity.language.tag)))
    }
    val outcome = activity.outcome
    activity.choices.forEach { choice ->
        Choice(choice, outcome, enabled = outcome == null && !locked, activity.language.tag) {
            onIntent(ChallengeIntent.Choose(choice.id))
        }
    }
    if (outcome != null && activity.kind != ChallengeKind.EXPLAIN) Verdict(outcome, activity.language.tag)
    Spacer(Modifier.height(4.dp))
    if (outcome == null && activity.kind == ChallengeKind.EXPLAIN) {
        HannunButton(
            stringResource(R.string.challenge_acknowledge),
            { onIntent(ChallengeIntent.Acknowledge) },
            Modifier.fillMaxWidth(),
            !locked,
        )
    }
    if (outcome != null) {
        HannunButton(
            stringResource(if (activity.last) R.string.challenge_finish else R.string.challenge_next),
            { onIntent(ChallengeIntent.Next) },
            Modifier.fillMaxWidth(),
            !locked,
            trailingArrow = true,
        )
    }
}

@Composable
private fun Choice(
    choice: ChallengeOptionUi,
    outcome: ChallengeOutcome?,
    enabled: Boolean,
    languageTag: String,
    onClick: () -> Unit,
) {
    val palette = LocalHannunPalette.current
    val right = outcome != null && choice.id == outcome.correctChoiceId
    val wrongPick = outcome != null && choice.id == outcome.selectedChoiceId && !right
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = HannunSpacing.Button).semantics { role = Role.Button },
        shape = RoundedCornerShape(HannunRadii.Control),
        color =
            when {
                right -> palette.ratingKnown
                wrongPick -> palette.ratingAgain
                else -> palette.surface
            },
        contentColor =
            when {
                right -> palette.onRatingKnown
                wrongPick -> palette.onRatingAgain
                else -> palette.onSurface
            },
        border = BorderStroke(1.dp, if (right || wrongPick) palette.outline else palette.border),
    ) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (choice.korean) {
                KoreanText(choice.text, choice.highlights, MaterialTheme.typography.titleLarge)
            } else {
                Text(choice.text, style = MaterialTheme.typography.bodyLarge.copy(localeList = LocaleList(languageTag)))
            }
            when {
                right -> Text(stringResource(R.string.challenge_right_answer), style = MaterialTheme.typography.labelMedium)
                wrongPick -> Text(stringResource(R.string.challenge_your_choice), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun Verdict(
    outcome: ChallengeOutcome,
    languageTag: String,
) {
    val palette = LocalHannunPalette.current
    val translated = LocaleList(languageTag)
    Surface(color = palette.resultNote, contentColor = palette.onResultNote, shape = RoundedCornerShape(HannunRadii.Control)) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                stringResource(if (outcome.correct == true) R.string.challenge_correct else R.string.challenge_incorrect),
                style = MaterialTheme.typography.titleMedium,
            )
            outcome.feedback?.let { Text(it, style = MaterialTheme.typography.bodyMedium.copy(localeList = translated)) }
            Text(outcome.explanation, style = MaterialTheme.typography.bodyMedium.copy(localeList = translated))
        }
    }
}

@Composable
private fun SummaryContent(
    summary: ChallengeSummary,
    enabled: Boolean,
    onIntent: (ChallengeIntent) -> Unit,
    onExit: () -> Unit,
) {
    val palette = LocalHannunPalette.current
    Text(
        stringResource(R.string.challenge_complete_title),
        Modifier.semantics { heading() },
        style = MaterialTheme.typography.headlineMedium,
    )
    Text(lessonTitle(summary.lessonId), style = MaterialTheme.typography.labelLarge, color = palette.brandInk)
    Text(
        stringResource(R.string.challenge_complete_score, summary.correct, summary.scored),
        style = MaterialTheme.typography.titleLarge,
        color = palette.primary,
    )
    Text(stringResource(R.string.challenge_complete_note), style = MaterialTheme.typography.bodyMedium, color = palette.muted)
    HannunButton(
        stringResource(R.string.challenge_more),
        { onIntent(ChallengeIntent.Lessons) },
        Modifier.fillMaxWidth(),
        enabled,
        trailingArrow = true,
    )
    HannunButton(stringResource(R.string.challenge_home), onExit, Modifier.fillMaxWidth(), enabled, prominent = false)
}

/** Korean sign text always uses the bundled Korean font and a ko locale for line breaking and TalkBack. */
@Composable
private fun KoreanText(
    text: String,
    highlights: List<ChallengeHighlight>,
    style: TextStyle,
    modifier: Modifier = Modifier,
) {
    val palette = LocalHannunPalette.current
    val annotated =
        buildAnnotatedString {
            append(text)
            // The span (not just the paragraph style) is what TalkBack reads to switch to a Korean voice.
            addStyle(SpanStyle(localeList = LocaleList("ko")), 0, text.length)
            highlights.filter { it.start >= 0 && it.end <= text.length && it.start < it.end }.forEach {
                addStyle(
                    SpanStyle(background = palette.studyTag, color = palette.onStudyTag, fontWeight = FontWeight.Bold),
                    it.start,
                    it.end,
                )
            }
        }
    Text(annotated, modifier, style = style.copy(fontFamily = HannunKorean, localeList = LocaleList("ko")))
}
