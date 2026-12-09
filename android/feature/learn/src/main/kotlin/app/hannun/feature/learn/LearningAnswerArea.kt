package app.hannun.feature.learn

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.hannun.core.designsystem.HannunDraftBadge
import app.hannun.core.designsystem.HannunKorean
import app.hannun.core.designsystem.LocalHannunPalette
import app.hannun.core.domain.model.AudioState
import app.hannun.core.domain.model.AudioStatus
import app.hannun.core.domain.model.Rating
import coil3.ImageLoader
import coil3.compose.AsyncImage

@Composable
internal fun LearningAnswerArea(
    state: LearnState,
    audio: AudioState,
    imageLoader: ImageLoader,
    imageModel: (String) -> Any,
    onIntent: (LearnIntent) -> Unit,
    chips: @Composable () -> Unit,
) {
    val reduced = state.motion == MotionMode.REDUCED
    if (reduced) {
        val strip = state.strip
        if (strip == null) {
            chips()
        } else {
            val enabled = state.phase == LearnPhase.Idle && state.operation == null && !state.exitRequested
            AnswerPill(strip, audio, imageLoader, imageModel, enabled, onIntent)
        }
        return
    }
    val enterOffset = with(LocalDensity.current) { -10.dp.roundToPx() }
    val exitOffset = with(LocalDensity.current) { 6.dp.roundToPx() }
    AnimatedContent(
        targetState = state.strip,
        contentKey = { it?.token },
        transitionSpec = {
            val enter = 300
            val exit = 250
            (
                fadeIn(tween(enter)) +
                    slideInVertically(tween(enter, easing = CubicBezierEasing(.2f, .9f, .25f, 1.1f))) {
                        enterOffset
                    } + scaleIn(tween(enter), initialScale = .96f)
            ) togetherWith
                (fadeOut(tween(exit)) + slideOutVertically(tween(exit)) { exitOffset })
        },
    ) { strip ->
        if (strip == null) {
            chips()
        } else {
            val enabled =
                strip.token == state.strip?.token &&
                    state.phase == LearnPhase.Idle &&
                    state.operation == null &&
                    !state.exitRequested
            AnswerPill(strip, audio, imageLoader, imageModel, enabled, onIntent)
        }
    }
}

@Composable
private fun AnswerPill(
    strip: AnswerStrip,
    audio: AudioState,
    imageLoader: ImageLoader,
    imageModel: (String) -> Any,
    enabled: Boolean,
    onIntent: (LearnIntent) -> Unit,
) {
    val palette = LocalHannunPalette.current
    val description = stringResource(R.string.learn_answer_accessibility, strip.card.korean, strip.card.meaning)
    val playing = audio.status in setOf(AudioStatus.PLAYING, AudioStatus.LOADING)
    Surface(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        color = palette.surface,
        shape =
            androidx.compose.foundation.shape
                .RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, palette.border),
    ) {
        Row(
            Modifier.padding(6.dp).heightIn(min = 48.dp).semantics {
                isTraversalGroup = true
                traversalIndex = 2f
            },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                Surface(
                    Modifier.size(36.dp),
                    shape = CircleShape,
                    border = BorderStroke(2.dp, if (strip.rating == Rating.GOT_IT) palette.ratingKnown else palette.ratingAgain),
                ) {
                    AsyncImage(
                        imageModel(strip.card.image),
                        null,
                        imageLoader,
                        Modifier.clip(CircleShape),
                        contentScale = ContentScale.Crop,
                    )
                }
                LearnIcon(
                    if (strip.rating == Rating.GOT_IT) LearnSymbol.CHECK else LearnSymbol.UNDO,
                    Modifier.align(Alignment.BottomEnd).size(14.dp).clearAndSetSemantics {},
                )
            }
            TextButton(
                { onIntent(LearnIntent.StripPhraseClicked) },
                Modifier.weight(1f).heightIn(min = 48.dp).semantics {
                    contentDescription = description
                    liveRegion = LiveRegionMode.Polite
                },
                enabled = enabled,
                colors = ButtonDefaults.textButtonColors(contentColor = palette.onSurface),
            ) {
                Column(Modifier.fillMaxWidth()) {
                    HannunDraftBadge(strip.card.unreviewed)
                    Text(
                        strip.card.korean,
                        fontFamily = HannunKorean,
                        color = palette.muted,
                        style = MaterialTheme.typography.labelMedium.copy(localeList = LocaleList("ko")),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (strip.card.fellBack) {
                        Text(
                            stringResource(R.string.learn_english_fallback),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                    Text(
                        strip.card.meaning,
                        style = MaterialTheme.typography.labelMedium.forCard(strip.card),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            LearningIconButton(
                if (playing) R.string.learn_stop else R.string.learn_strip_listen,
                if (playing) LearnSymbol.STOP else LearnSymbol.SOUND,
                enabled,
                background = palette.audioSoft,
                foreground = palette.audioInk,
            ) { onIntent(LearnIntent.StripListenClicked) }
        }
    }
}
