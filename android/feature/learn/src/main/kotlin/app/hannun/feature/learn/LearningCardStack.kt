package app.hannun.feature.learn

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.hannun.core.designsystem.HannunButton
import app.hannun.core.designsystem.HannunKorean
import app.hannun.core.designsystem.LocalHannunPalette
import app.hannun.core.domain.model.Rating
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

@Composable
internal fun LearningCardStack(
    state: LearnState,
    imageLoader: ImageLoader,
    imageModel: (String) -> Any,
    onIntent: (LearnIntent) -> Unit,
    nudge: Int,
    reload: Int,
    onComposition: () -> Unit,
    modifier: Modifier,
    zoomFocus: FocusRequester,
    interactionEnabled: Boolean = true,
    showJapaneseReading: Boolean = false,
) {
    val front = state.front ?: return
    val japanese =
        MaterialTheme.typography.bodyMedium.localeList
            ?.get(0)
            ?.language == "ja"
    val palette = LocalHannunPalette.current
    val density = LocalDensity.current.density
    val canRecover = interactionEnabled && state.phase == LearnPhase.Idle && state.operation == null && !state.exitRequested
    val interactive = canRecover && !state.imageError
    val latestIntent by rememberUpdatedState(onIntent)
    val offset = remember { Animatable(0f) }
    val rotation = remember { Animatable(0f) }
    val opacity = remember { Animatable(1f) }
    val rise = remember { Animatable(1f) }
    val motionScope = rememberCoroutineScope()
    val shake = remember { Animatable(0f) }
    SideEffect(onComposition)
    LaunchedEffect(front.id) {
        if (state.token > 0) {
            rise.snapTo(0f)
            if (state.motion == MotionMode.REDUCED) {
                rise.snapTo(1f)
            } else {
                rise.animateTo(
                    1f,
                    tween(CardMotion.duration(CardAnimation.RISE, state.motion), easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)),
                )
            }
        }
    }
    LaunchedEffect(nudge, state.phase == LearnPhase.Idle, state.motion) {
        shake.snapTo(0f)
        if (nudge > 0 && state.phase == LearnPhase.Idle && state.motion == MotionMode.FULL) {
            shake.animateTo(
                0f,
                keyframes {
                    durationMillis = 420
                    0f at 0
                    -10f at 105
                    10f at 252
                    0f at 420
                },
            )
        }
    }
    BoxWithConstraints(modifier.padding(bottom = 22.dp)) {
        val width = maxWidth.value
        val gesture = remember(width) { CardGestureStateMachine(width) }
        val committing = state.phase as? LearnPhase.Committing
        LaunchedEffect(committing?.token, state.motion) {
            val phase = committing ?: return@LaunchedEffect
            val raw = offset.value
            offset.snapTo(raw * 0.8f)
            rotation.snapTo(raw / 30f)
            val target = CardMotion.flight(phase.direction, width)
            val duration = CardMotion.duration(CardAnimation.FLIGHT, state.motion)
            val easing = CubicBezierEasing(0.4f, 0f, 0.6f, 1f)
            if (duration == 0) {
                offset.snapTo(target.translationX)
                rotation.snapTo(target.rotation)
                opacity.snapTo(target.alpha)
            } else {
                coroutineScope {
                    launch { offset.animateTo(target.translationX, tween(duration, easing = easing)) }
                    launch { rotation.animateTo(target.rotation, tween(duration, easing = easing)) }
                    launch { opacity.animateTo(target.alpha, tween(duration, easing = easing)) }
                }
            }
            latestIntent(LearnIntent.FlightFinished(phase.token))
        }
        val returning = state.phase as? LearnPhase.Returning
        LaunchedEffect(returning?.token, state.motion) {
            val phase = returning ?: return@LaunchedEffect
            if (state.motion == MotionMode.REDUCED) {
                offset.snapTo(0f)
                rotation.snapTo(0f)
                opacity.snapTo(1f)
            } else {
                coroutineScope {
                    launch { offset.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = 400f)) }
                    launch { rotation.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = 400f)) }
                    launch { opacity.animateTo(1f) }
                }
            }
            gesture.reset()
            latestIntent(LearnIntent.ReturnFinished(phase.token))
        }
        state.stack.reversed().forEachIndexed { reversedIndex, card ->
            val depth = state.stack.size - reversedIndex
            Surface(
                Modifier
                    .fillMaxWidth()
                    .wrapContentHeight(Alignment.Top, unbounded = true)
                    .height(maxHeight + 22.dp)
                    .testTag("learn-back-$depth")
                    .graphicsLayer {
                        val frame = CardMotion.stack(depth, offset.value)
                        translationY = frame.translationY * density
                        scaleX = frame.scale
                        scaleY = frame.scale
                    }.clearAndSetSemantics {},
                shape = RoundedCornerShape(24.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.border),
                shadowElevation = 1.dp,
            ) {
                CardPhoto(
                    card,
                    imageLoader,
                    imageModel,
                    0,
                    false,
                    {},
                    Modifier.padding(start = 14.dp, end = 14.dp, top = 64.dp, bottom = 70.dp).clip(RoundedCornerShape(20.dp)).alpha(
                        if (depth ==
                            2
                        ) {
                            0.45f
                        } else {
                            1f
                        },
                    ),
                )
            }
        }
        val again = stringResource(R.string.learn_again)
        val gotIt = stringResource(R.string.learn_got_it)
        Surface(
            Modifier
                .fillMaxSize()
                .testTag("learn-card")
                .pointerInput(front.id, interactive) {
                    coroutineScope {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            gesture.down(down.id.value, down.position.x / density, down.position.y / density, down.isConsumed, interactive)
                            if (!interactive || down.isConsumed) return@awaitEachGesture
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    // Compose represents platform cancellation as consumed synthetic up changes.
                                    val output =
                                        when {
                                            !change.pressed && change.isConsumed -> gesture.cancel(down.id.value)
                                            change.pressed ->
                                                gesture.move(
                                                    down.id.value,
                                                    change.position.x / density,
                                                    change.position.y / density,
                                                )
                                            else -> gesture.up(down.id.value, change.position.x / density, change.position.y / density)
                                        }
                                    when (output) {
                                        is GestureOutput.Drag -> {
                                            change.consume()
                                            motionScope.launch { offset.snapTo(output.dx) }
                                        }
                                        is GestureOutput.Commit -> {
                                            change.consume()
                                            latestIntent(LearnIntent.Commit(output.rating, CommitSource.SWIPE))
                                        }
                                        GestureOutput.Tap -> latestIntent(LearnIntent.CardTapped)
                                        GestureOutput.SnapBack ->
                                            motionScope.launch {
                                                offset.animateTo(
                                                    0f,
                                                    spring(dampingRatio = 0.7f, stiffness = 400f),
                                                )
                                            }
                                        else -> Unit
                                    }
                                    if (!change.pressed) break
                                }
                            } finally {
                                if (gesture.phase != GesturePhase.COMMITTED && gesture.cancel(down.id.value) == GestureOutput.SnapBack) {
                                    motionScope.launch {
                                        offset.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = 400f))
                                    }
                                }
                            }
                        }
                    }
                }.graphicsLayer {
                    val direct = state.phase != LearnPhase.Idle
                    translationX =
                        (if (direct) offset.value else CardMotion.follow(offset.value).translationX) * density + shake.value * density
                    rotationZ = (if (direct) rotation.value else CardMotion.follow(offset.value).rotation) + shake.value * 0.15f
                    alpha = opacity.value
                    scaleX = 0.94f + 0.06f * rise.value
                    scaleY = 0.94f + 0.06f * rise.value
                    translationY = (1f - rise.value) * 12f * density
                }.semantics(mergeDescendants = true) {
                    isTraversalGroup = true
                    traversalIndex = 1f
                    role = Role.Button
                    if (interactive) {
                        customActions =
                            listOf(
                                CustomAccessibilityAction(again) {
                                    latestIntent(LearnIntent.Commit(Rating.AGAIN, CommitSource.BUTTON))
                                    true
                                },
                                CustomAccessibilityAction(gotIt) {
                                    latestIntent(LearnIntent.Commit(Rating.GOT_IT, CommitSource.BUTTON))
                                    true
                                },
                            )
                        onClick {
                            latestIntent(LearnIntent.CardTapped)
                            true
                        }
                    }
                },
            shape = RoundedCornerShape(24.dp),
            color = palette.surface,
            border = BorderStroke(1.dp, palette.border),
            shadowElevation = 1.dp,
        ) {
            Box {
                Column(Modifier.fillMaxSize().padding(15.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = palette.studyTag,
                            contentColor = palette.onStudyTag,
                            border = BorderStroke(1.dp, palette.studyTagBorder),
                        ) {
                            Text(
                                categoryName(front.category),
                                Modifier.padding(horizontal = 13.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelMedium.copy(lineHeight = if (japanese) 19.2.sp else 18.sp),
                            )
                        }
                        LearningIconButton(
                            R.string.learn_zoom,
                            LearnSymbol.ZOOM,
                            interactive,
                            modifier = Modifier.focusRequester(zoomFocus).focusProperties { canFocus = true },
                        ) {
                            onIntent(LearnIntent.ZoomClicked)
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("learn-photo")
                            .clip(RoundedCornerShape(20.dp)),
                    ) {
                        CardPhoto(front, imageLoader, imageModel, reload, true, onIntent, Modifier.fillMaxSize())
                        if (state.imageError) {
                            Surface(Modifier.fillMaxSize(), color = palette.surfaceLow) {
                                Column(
                                    Modifier.padding(12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Text(stringResource(R.string.learn_image_error))
                                    HannunButton(
                                        stringResource(R.string.learn_retry_image),
                                        { onIntent(LearnIntent.RetryImage) },
                                        enabled = canRecover,
                                    )
                                    HannunButton(
                                        stringResource(R.string.learn_skip),
                                        { onIntent(LearnIntent.SkipCard) },
                                        enabled = canRecover,
                                    )
                                }
                            }
                        }
                    }
                    Column(
                        Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            AnnotatedString(
                                front.korean,
                                listOf(AnnotatedString.Range(SpanStyle(localeList = LocaleList("ko")), 0, front.korean.length)),
                            ),
                            fontFamily = HannunKorean,
                            fontSize = 36.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.02).em,
                            style = MaterialTheme.typography.headlineLarge.copy(localeList = LocaleList("ko")),
                        )
                        Text(
                            stringResource(R.string.learn_hint),
                            color = palette.muted,
                            style = MaterialTheme.typography.labelMedium.copy(lineHeight = if (japanese) 19.2.sp else 18.sp),
                        )
                        if (showJapaneseReading && front.reading != null) {
                            Text(
                                front.reading,
                                style = MaterialTheme.typography.bodySmall.copy(localeList = LocaleList("ja")),
                                color = palette.muted,
                            )
                        }
                    }
                }
                listOf(Rating.AGAIN, Rating.GOT_IT).forEach { rating ->
                    Surface(
                        Modifier
                            .align(
                                if (rating ==
                                    Rating.AGAIN
                                ) {
                                    Alignment.TopStart
                                } else {
                                    Alignment.TopEnd
                                },
                            ).padding(top = 70.dp, start = 18.dp, end = 18.dp)
                            .graphicsLayer {
                                alpha = CardMotion.stamp(rating, offset.value)
                                rotationZ =
                                    if (rating == Rating.AGAIN) -10f else 10f
                            }.clearAndSetSemantics {},
                        color = if (rating == Rating.AGAIN) palette.ratingAgain else palette.ratingKnown,
                        contentColor =
                            if (rating ==
                                Rating.AGAIN
                            ) {
                                palette.onRatingAgain
                            } else {
                                palette.onRatingKnown
                            },
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(
                            stringResource(if (rating == Rating.AGAIN) R.string.learn_stamp_again else R.string.learn_stamp_known),
                            Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CardPhoto(
    card: CardUi,
    loader: ImageLoader,
    model: (String) -> Any,
    retry: Int,
    focus: Boolean,
    onIntent: (LearnIntent) -> Unit,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val color = LocalHannunPalette.current.primary
    BoxWithConstraints(modifier) {
        val width = (maxWidth.value * density).toInt().coerceAtLeast(1)
        val height = (maxHeight.value * density).toInt().coerceAtLeast(1)
        val request =
            remember(card.id, card.image, width, height, retry) {
                ImageRequest
                    .Builder(context)
                    .data(model(card.image))
                    .size(width, height)
                    .build()
            }
        AsyncImage(
            request,
            null,
            imageLoader = loader,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            onSuccess = { if (focus) onIntent(LearnIntent.ImageLoaded(card.id)) },
            onError = { if (focus) onIntent(LearnIntent.ImageFailed(card.id)) },
        )
        if (focus) {
            Canvas(Modifier.fillMaxSize()) {
                val region = card.focus
                val topLeft = Offset((size.width * region.x).toFloat(), (size.height * region.y).toFloat())
                val bounds = Size((size.width * region.width).toFloat(), (size.height * region.height).toFloat())
                drawRoundRect(color.copy(alpha = 0.2f), topLeft, bounds, CornerRadius(8f * density), style = Stroke(10.5f * density))
                drawRoundRect(color, topLeft, bounds, CornerRadius(8f * density), style = Stroke(2.5f * density))
            }
        }
    }
}
