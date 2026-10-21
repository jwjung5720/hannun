package app.hannun.feature.learn

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hannun.core.designsystem.HannunArrow
import app.hannun.core.designsystem.HannunButton
import app.hannun.core.designsystem.HannunDraftBadge
import app.hannun.core.designsystem.HannunKorean
import app.hannun.core.designsystem.HannunSpacing
import app.hannun.core.designsystem.HannunTextButton
import app.hannun.core.designsystem.HannunToastHost
import app.hannun.core.designsystem.LocalHannunPalette
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.AudioState
import app.hannun.core.domain.model.AudioStatus
import app.hannun.core.domain.model.Category
import app.hannun.core.domain.model.Rating
import app.hannun.core.domain.model.SessionId
import app.hannun.core.domain.port.ReportActions
import coil3.ImageLoader
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch

@Composable
fun LearnScreen(
    state: LearnState,
    onIntent: (LearnIntent) -> Unit,
    imageLoader: ImageLoader,
    imageModel: (String) -> Any,
    effects: Flow<LearnEffect> = emptyFlow(),
    onResult: (SessionId) -> Unit = {},
    onHome: () -> Unit = {},
    onRetry: () -> Unit = {},
    onEffect: (LearnEffect) -> Unit = {},
    onCardComposition: () -> Unit = {},
    onGlobalMessage: ((String) -> Unit)? = null,
    audio: AudioState = AudioState(),
    reportContext: ReportContext = ReportContext(),
    reportActions: ReportActions? = null,
    showJapaneseReading: Boolean = false,
) {
    val palette = LocalHannunPalette.current
    val japanese =
        MaterialTheme.typography.bodyMedium.localeList
            ?.get(0)
            ?.language == "ja"
    val largeFont = LocalDensity.current.fontScale >= 1.5f
    val uiLanguage = if (japanese) AppLanguage.JA else AppLanguage.EN
    // A retained ViewModel is rendered once before its language-refresh effect can update the state.
    val retainedAnswer = state.localeReady && state.strip?.card?.let { !it.fellBack && it.contentLanguage != uiLanguage } == true
    val localizing = state.localizing || retainedAnswer
    val localeBlocked = localizing || !state.localeReady || state.error == LearnError.CONTENT
    val available = state.phase == LearnPhase.Idle && state.operation == null && !state.loading && !localeBlocked && !state.exitRequested
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val resources by rememberUpdatedState(LocalResources.current)
    val localeTag = resources.configuration.locales.toLanguageTags()
    val focus = remember { FocusRequester() }
    val zoomFocus = remember { FocusRequester() }
    var zoomId by rememberSaveable { mutableStateOf<String?>(null) }
    var reportId by rememberSaveable { mutableStateOf<String?>(null) }
    var leaveConfirmation by remember { mutableStateOf(false) }
    var nudge by remember { mutableIntStateOf(0) }
    var reload by remember { mutableIntStateOf(0) }
    var phrase by remember { mutableStateOf<CardUi?>(null) }
    LaunchedEffect(localeTag) {
        phrase = null
        snackbar.currentSnackbarData?.dismiss()
    }
    val latestState by rememberUpdatedState(state)
    val latestLanguage by rememberUpdatedState(uiLanguage)
    val latestIntent by rememberUpdatedState(onIntent)
    val latestHome by rememberUpdatedState(onHome)
    val latestResult by rememberUpdatedState(onResult)
    val latestEffect by rememberUpdatedState(onEffect)
    val latestMessage by rememberUpdatedState(onGlobalMessage)
    val canLeave = state.phase == LearnPhase.Idle && state.operation == null && !state.exitRequested
    val overlayOpen = zoomId != null || reportId != null || phrase != null || leaveConfirmation
    val interactive = available && !overlayOpen
    val closeZoom = {
        zoomId = null
        scope.launch {
            withFrameNanos { }
            zoomFocus.requestFocus()
        }
        Unit
    }
    BackHandler {
        when {
            zoomId != null -> closeZoom()
            reportId != null -> reportId = null
            phrase != null -> phrase = null
            leaveConfirmation -> leaveConfirmation = false
            canLeave -> latestIntent(LearnIntent.LeaveClicked)
        }
    }
    LaunchedEffect(focus) { focus.requestFocus() }
    LaunchedEffect(effects, snackbar) {
        effects.collect { effect ->
            when (effect) {
                LearnEffect.Nudge -> nudge++
                is LearnEffect.ReloadImage -> reload++
                LearnEffect.ShowHint -> scope.launch { snackbar.showSnackbar(resources.getString(R.string.learn_nudge)) }
                is LearnEffect.LastAnswer -> {
                    val current = latestState
                    if (current.localeReady &&
                        !current.localizing &&
                        current.error != LearnError.CONTENT &&
                        effect.card.contentLanguage == latestLanguage
                    ) {
                        resources.getString(R.string.learn_answer_toast, effect.card.korean, effect.card.meaning).let { message ->
                            latestMessage?.invoke(message) ?: scope.launch { snackbar.showSnackbar(message) }
                        }
                    }
                }
                LearnEffect.NoCards ->
                    resources.getString(R.string.learn_no_cards).let { message ->
                        latestMessage?.invoke(message) ?: scope.launch { snackbar.showSnackbar(message) }
                    }
                LearnEffect.ConfirmLeave ->
                    if (latestState.phase == LearnPhase.Idle && latestState.operation == null) {
                        zoomId = null
                        reportId = null
                        phrase = null
                        leaveConfirmation = true
                    }
                is LearnEffect.OpenPhrase ->
                    if (latestState.phase == LearnPhase.Idle && latestState.operation == null) {
                        zoomId = null
                        reportId = null
                        leaveConfirmation = false
                        phrase = latestState.strip?.card?.takeIf { it.id == effect.cardId }
                    }
                is LearnEffect.OpenZoom ->
                    if (latestState.phase == LearnPhase.Idle && latestState.operation == null) {
                        reportId = null
                        phrase = null
                        leaveConfirmation = false
                        zoomId =
                            latestState.front
                                ?.id
                                ?.value
                                ?.takeIf { it == effect.cardId.value }
                    }
                is LearnEffect.OpenReport ->
                    if (latestState.phase == LearnPhase.Idle && latestState.operation == null) {
                        zoomId = null
                        phrase = null
                        leaveConfirmation = false
                        reportId =
                            latestState.front
                                ?.id
                                ?.value
                                ?.takeIf { it == effect.cardId.value }
                    }
                LearnEffect.NavigateHome -> latestHome()
                is LearnEffect.NavigateToResult -> latestResult(effect.sessionId)
                // Durable phase state drives flights/returns, including after UI recreation.
                is LearnEffect.Fly, is LearnEffect.Return -> Unit
                else -> latestEffect(effect)
            }
        }
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(palette.background)
            .testTag("learn-screen")
            .focusRequester(focus)
            .onPreviewKeyEvent { event ->
                val rating =
                    when (event.key) {
                        Key.DirectionLeft -> Rating.AGAIN
                        Key.DirectionRight -> Rating.GOT_IT
                        else -> null
                    }
                if (rating != null) {
                    if (interactive && !state.imageError && event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) {
                        latestIntent(LearnIntent.Commit(rating, CommitSource.KEY))
                    }
                    true
                } else {
                    false
                }
            }.focusable(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(Modifier.widthIn(max = HannunSpacing.MaximumWidth).fillMaxSize().semantics { isTraversalGroup = true }) {
            Row(
                Modifier.fillMaxWidth().height(HannunSpacing.Header).padding(horizontal = 12.dp).semantics {
                    isTraversalGroup = true
                    traversalIndex =
                        0f
                },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LearningIconButton(
                    R.string.learn_close,
                    LearnSymbol.CLOSE,
                    canLeave && !overlayOpen,
                    modifier =
                        Modifier.semantics {
                            traversalIndex =
                                0f
                        },
                ) { onIntent(LearnIntent.LeaveClicked) }
                Column(Modifier.semantics { traversalIndex = 1f }, horizontalAlignment = Alignment.CenterHorizontally) {
                    val view = state.view
                    val shown = if (view == null) 0 else minOf(view.completedCount + 1, view.plannedCount)
                    Text(
                        stringResource(R.string.learn_position, shown, view?.plannedCount ?: 0),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    state.front?.takeIf { !largeFont }?.let {
                        if (it.unreviewed) {
                            HannunDraftBadge(true)
                        } else {
                            Text(
                                categoryName(it.category),
                                color = palette.brandInk,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
                LearningIconButton(
                    R.string.learn_undo,
                    LearnSymbol.UNDO,
                    interactive && state.undoAvailable,
                    modifier = Modifier.semantics { traversalIndex = 2f },
                    background = palette.surfaceLow,
                ) {
                    onIntent(LearnIntent.UndoClicked)
                }
            }
            val view = state.view
            if (view != null && view.plannedCount > 0) SegmentedProgress(view.completedCount, view.plannedCount)
            val front = state.front
            if (front == null) {
                Column(
                    Modifier.weight(1f).fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    if (state.loading || localizing) CircularProgressIndicator()
                    Text(
                        stringResource(
                            when (state.error) {
                                LearnError.STORAGE -> R.string.learn_load_error
                                LearnError.CONTENT -> R.string.learn_content_error
                                LearnError.UNAVAILABLE -> R.string.learn_unavailable
                                null -> R.string.learn_loading
                            },
                        ),
                    )
                    if (state.error != null) {
                        HannunButton(stringResource(R.string.learn_retry), onRetry)
                        HannunTextButton(stringResource(R.string.learn_home), onHome)
                    }
                }
            } else {
                if (state.error == LearnError.STORAGE) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(
                                when (state.retry) {
                                    LearnRetry.Undo -> R.string.learn_undo_error
                                    LearnRetry.Skip -> R.string.learn_skip_error
                                    else -> R.string.learn_storage_error
                                },
                            ),
                            Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                            color = palette.error,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        if (state.retry != null) {
                            HannunTextButton(
                                stringResource(R.string.learn_retry),
                                { onIntent(LearnIntent.RetryFailed) },
                                enabled = interactive,
                            )
                        }
                    }
                }
                if (localeBlocked) {
                    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (localizing) CircularProgressIndicator()
                        Text(stringResource(if (localizing) R.string.learn_loading else R.string.learn_content_error))
                        if (!localizing) HannunButton(stringResource(R.string.learn_retry), onRetry)
                    }
                }
                // Keep the motion coroutine alive while masking stale-language content and semantics.
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 4.dp)
                        .alpha(if (localeBlocked) 0f else 1f)
                        .then(if (localeBlocked) Modifier.clearAndSetSemantics {} else Modifier),
                ) {
                    key(front.id) {
                        LearningCardStack(
                            state,
                            imageLoader,
                            imageModel,
                            onIntent,
                            nudge,
                            reload,
                            onCardComposition,
                            Modifier.weight(1f).fillMaxWidth(),
                            zoomFocus,
                            !overlayOpen && !localeBlocked,
                            showJapaneseReading && japanese,
                        )
                    }
                    LearningAnswerArea(state, audio, imageLoader, imageModel, onIntent) {
                        Row(
                            Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 8.dp).clearAndSetSemantics {
                            },
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Surface(
                                color = palette.primarySoft,
                                contentColor = palette.onRatingAgain,
                                shape = CircleShape,
                                border = BorderStroke(1.dp, palette.ratingAgain),
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    HannunArrow(Modifier.size(14.dp), back = true, color = palette.onRatingAgain)
                                    Text(
                                        stringResource(R.string.learn_not_sure),
                                        style =
                                            MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 11.sp,
                                                lineHeight = if (japanese) 17.6.sp else 16.5.sp,
                                            ),
                                    )
                                }
                            }
                            Surface(
                                color = palette.secondarySoft,
                                contentColor = palette.onRatingKnown,
                                shape = CircleShape,
                                border = BorderStroke(1.dp, palette.ratingKnown),
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        stringResource(R.string.learn_know),
                                        style =
                                            MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 11.sp,
                                                lineHeight = if (japanese) 17.6.sp else 16.5.sp,
                                            ),
                                    )
                                    HannunArrow(Modifier.size(14.dp), color = palette.onRatingKnown)
                                }
                            }
                        }
                    }
                }
                if (audio.status == AudioStatus.ERROR) {
                    Text(
                        stringResource(R.string.learn_audio_error),
                        Modifier.padding(horizontal = 20.dp).semantics { liveRegion = LiveRegionMode.Polite },
                        color = palette.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                val playing = audio.status in setOf(AudioStatus.PLAYING, AudioStatus.LOADING)
                Box(
                    Modifier.semantics {
                        isTraversalGroup = true
                        traversalIndex = 3f
                    },
                ) {
                    RatingBar(interactive, !state.imageError, playing, onIntent)
                }
            }
        }
        HannunToastHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 80.dp))
    }
    state.front?.takeIf { it.id.value == reportId }?.let { card ->
        ReportSheet(card, reportContext, reportActions) { reportId = null }
    }
    state.front?.takeIf { it.id.value == zoomId }?.let { card ->
        PhotoZoomDialog(card, imageLoader, imageModel, closeZoom)
    }
    phrase?.takeIf { it.fellBack || it.contentLanguage == uiLanguage }?.let { card ->
        AlertDialog(
            onDismissRequest = { phrase = null },
            title = {
                app.hannun.core.designsystem
                    .HannunImmersiveDialog()
                Text(stringResource(R.string.learn_phrase_title))
            },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (card.fellBack) Text(stringResource(R.string.learn_english_fallback))
                    if (card.context.isNotBlank()) Text(card.context, style = MaterialTheme.typography.bodyMedium.forCard(card))
                    card.note?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall.forCard(card)) }
                    Text(
                        card.phraseKorean,
                        fontFamily = HannunKorean,
                        style = MaterialTheme.typography.bodyLarge.copy(localeList = LocaleList("ko")),
                    )
                    Text(card.phraseText, style = MaterialTheme.typography.bodyMedium.forCard(card))
                }
            },
            confirmButton = { HannunTextButton(stringResource(R.string.learn_phrase_close), { phrase = null }) },
        )
    }
    if (leaveConfirmation) {
        AlertDialog(
            onDismissRequest = { leaveConfirmation = false },
            title = {
                app.hannun.core.designsystem
                    .HannunImmersiveDialog()
                Text(stringResource(R.string.learn_leave_title))
            },
            text = { Text(stringResource(R.string.learn_leave_body)) },
            confirmButton = {
                HannunTextButton(stringResource(R.string.learn_leave_confirm), {
                    leaveConfirmation = false
                    onIntent(LearnIntent.LeaveConfirmed)
                })
            },
            dismissButton = { HannunTextButton(stringResource(R.string.learn_leave_cancel), { leaveConfirmation = false }) },
        )
    }
}

@Composable
private fun SegmentedProgress(
    completed: Int,
    total: Int,
) {
    val palette = LocalHannunPalette.current
    val label = stringResource(R.string.learn_progress, completed, total)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp).semantics {
            contentDescription = label
            progressBarRangeInfo = ProgressBarRangeInfo(completed.toFloat(), 0f..total.toFloat())
        },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        repeat(total) { index ->
            Spacer(Modifier.weight(1f).height(6.dp).background(if (index < completed) palette.primary else palette.border, CircleShape))
        }
    }
}

@Composable
private fun RatingBar(
    enabled: Boolean,
    imageReady: Boolean,
    playing: Boolean,
    onIntent: (LearnIntent) -> Unit,
) {
    val palette = LocalHannunPalette.current
    val expandedJapanese =
        LocalDensity.current.fontScale >= 1.2f &&
            MaterialTheme.typography.bodyMedium.localeList
                ?.get(0)
                ?.language == "ja"
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        if (expandedJapanese) {
            Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    LearningIconButton(R.string.learn_report, LearnSymbol.MORE, enabled) { onIntent(LearnIntent.ReportClicked) }
                    LearningIconButton(
                        if (playing) R.string.learn_stop else R.string.learn_listen,
                        if (playing) LearnSymbol.STOP else LearnSymbol.SOUND,
                        enabled && imageReady,
                        background = palette.audioSoft,
                        foreground = palette.audioInk,
                    ) { onIntent(LearnIntent.ListenClicked) }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    RatingButton(
                        R.string.learn_again,
                        LearnSymbol.CLOSE,
                        palette.ratingAgain,
                        palette.onRatingAgain,
                        enabled && imageReady,
                        Modifier.weight(1f),
                    ) {
                        onIntent(LearnIntent.Commit(Rating.AGAIN, CommitSource.BUTTON))
                    }
                    RatingButton(
                        R.string.learn_got_it,
                        LearnSymbol.CHECK,
                        palette.ratingKnown,
                        palette.onRatingKnown,
                        enabled && imageReady,
                        Modifier.weight(1f),
                    ) {
                        onIntent(LearnIntent.Commit(Rating.GOT_IT, CommitSource.BUTTON))
                    }
                }
            }
        } else {
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LearningIconButton(R.string.learn_report, LearnSymbol.MORE, enabled) { onIntent(LearnIntent.ReportClicked) }
                RatingButton(
                    R.string.learn_again,
                    LearnSymbol.CLOSE,
                    palette.ratingAgain,
                    palette.onRatingAgain,
                    enabled && imageReady,
                    Modifier.weight(1f),
                ) { onIntent(LearnIntent.Commit(Rating.AGAIN, CommitSource.BUTTON)) }
                LearningIconButton(
                    if (playing) R.string.learn_stop else R.string.learn_listen,
                    if (playing) LearnSymbol.STOP else LearnSymbol.SOUND,
                    enabled && imageReady,
                    background = palette.audioSoft,
                    foreground = palette.audioInk,
                ) {
                    onIntent(LearnIntent.ListenClicked)
                }
                RatingButton(
                    R.string.learn_got_it,
                    LearnSymbol.CHECK,
                    palette.ratingKnown,
                    palette.onRatingKnown,
                    enabled && imageReady,
                    Modifier.weight(1f),
                ) { onIntent(LearnIntent.Commit(Rating.GOT_IT, CommitSource.BUTTON)) }
            }
        }
    }
}

@Composable
private fun RatingButton(
    label: Int,
    icon: LearnSymbol,
    background: Color,
    foreground: Color,
    enabled: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Button(
        onClick,
        modifier.heightIn(min = 52.dp),
        enabled,
        shape =
            androidx.compose.foundation.shape
                .RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = background, contentColor = foreground),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
    ) {
        if (LocalDensity.current.fontScale < 1.5f) {
            LearnIcon(icon, Modifier.size(18.dp))
            Spacer(Modifier.size(4.dp))
        }
        Text(stringResource(label), style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
internal fun LearningIconButton(
    label: Int,
    icon: LearnSymbol,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    background: Color = Color.Transparent,
    foreground: Color = LocalHannunPalette.current.onSurface,
    onClick: () -> Unit,
) {
    val description = stringResource(label)
    IconButton(onClick, modifier.size(48.dp).background(background, CircleShape).semantics { contentDescription = description }, enabled) {
        LearnIcon(icon, color = if (enabled) foreground else LocalHannunPalette.current.muted.copy(alpha = 0.38f))
    }
}

@Composable
internal fun categoryName(category: Category): String =
    stringResource(
        when (category) {
            Category.DAILY -> R.string.learn_daily
            Category.TRANSPORT -> R.string.learn_transport
            Category.SHOPPING -> R.string.learn_shopping
            Category.FOOD -> R.string.learn_food
            Category.SIGHTS -> R.string.learn_sights
        },
    )
