package app.hannun.feature.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hannun.core.designsystem.HannunBackButton
import app.hannun.core.designsystem.HannunButton
import app.hannun.core.designsystem.HannunSpacing
import app.hannun.core.designsystem.HannunTextButton
import app.hannun.core.designsystem.HannunWordmark
import app.hannun.core.designsystem.LocalHannunPalette

@Composable
fun OnboardingScreen(
    state: OnboardingState,
    onNext: () -> Unit,
    onBack: () -> Unit,
    onSkip: () -> Unit,
    onPrivacy: () -> Unit,
    onRetry: () -> Unit = {},
) {
    val colors = LocalHannunPalette.current
    val bodyScroll = key(state.step) { rememberScrollState() }
    BackHandler(enabled = state.step > 0 && !state.saving && !state.loading && !state.loadFailed, onBack = onBack)
    Box(Modifier.fillMaxSize().background(colors.background), contentAlignment = Alignment.TopCenter) {
        if (state.loading) {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator()
                Text(stringResource(R.string.onboarding_loading), Modifier.padding(HannunSpacing.Screen))
            }
        } else if (state.loadFailed) {
            Column(
                Modifier.align(Alignment.Center).padding(HannunSpacing.Screen),
                verticalArrangement = Arrangement.spacedBy(HannunSpacing.Small),
            ) {
                Text(stringResource(R.string.onboarding_load_error), style = MaterialTheme.typography.bodyMedium)
                HannunButton(stringResource(R.string.onboarding_retry), onRetry)
            }
        } else {
            Column(Modifier.widthIn(max = HannunSpacing.MaximumWidth).fillMaxSize()) {
                Row(
                    Modifier.fillMaxWidth().height(HannunSpacing.Header).padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (state.step ==
                        0
                    ) {
                        HannunWordmark()
                    } else {
                        HannunBackButton(stringResource(R.string.onboarding_back), onBack, enabled = !state.saving)
                    }
                    HannunTextButton(stringResource(R.string.onboarding_skip), onSkip, enabled = !state.saving)
                }
                Column(
                    Modifier
                        .weight(
                            1f,
                        ).fillMaxWidth()
                        .verticalScroll(bodyScroll)
                        .padding(horizontal = HannunSpacing.Screen)
                        .padding(top = 16.dp),
                ) {
                    val overline =
                        when (state.step) {
                            0 -> R.string.onboarding_welcome_overline
                            1 -> R.string.onboarding_how_overline
                            else -> R.string.onboarding_ready_overline
                        }
                    val title =
                        when (state.step) {
                            0 -> R.string.onboarding_welcome_title
                            1 -> R.string.onboarding_how_title
                            else -> R.string.onboarding_ready_title
                        }
                    Text(
                        stringResource(overline),
                        style =
                            if (MaterialTheme.typography.bodyMedium.localeList
                                    ?.get(0)
                                    ?.language ==
                                "ja"
                            ) {
                                MaterialTheme.typography.labelSmall
                            } else {
                                MaterialTheme.typography.labelSmall.copy(lineHeight = 15.sp, letterSpacing = 1.7.sp)
                            },
                        color = colors.muted,
                    )
                    Spacer(Modifier.height(20.dp))
                    Text(stringResource(title), style = MaterialTheme.typography.displaySmall, modifier = Modifier.semantics { heading() })
                    Spacer(Modifier.height(16.dp))
                    when (state.step) {
                        0 -> {
                            Text(
                                stringResource(R.string.onboarding_welcome_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.muted,
                                minLines = 3,
                            )
                            Spacer(Modifier.height(24.dp))
                            Image(
                                painterResource(R.drawable.onboarding_sign),
                                stringResource(R.string.onboarding_photo_alt),
                                Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(RoundedCornerShape(24.dp)),
                                contentScale = ContentScale.Crop,
                            )
                        }
                        1 -> {
                            Instruction(R.string.onboarding_number_one, R.string.onboarding_read_title, R.string.onboarding_read_body)
                            Instruction(R.string.onboarding_number_two, R.string.onboarding_meaning_title, R.string.onboarding_meaning_body)
                            Instruction(R.string.onboarding_number_three, R.string.onboarding_swipe_title, R.string.onboarding_swipe_body)
                        }
                        else -> {
                            Text(
                                stringResource(R.string.onboarding_ready_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.muted,
                            )
                            Spacer(Modifier.height(24.dp))
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = colors.surface,
                                border = androidx.compose.foundation.BorderStroke(1.dp, colors.border),
                            ) {
                                Column(Modifier.padding(18.dp)) {
                                    Text(stringResource(R.string.onboarding_storage_title), style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        stringResource(R.string.onboarding_storage_body),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.muted,
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    HannunTextButton(stringResource(R.string.onboarding_privacy), onPrivacy)
                                }
                            }
                        }
                    }
                    if (state.saveFailed) {
                        Text(
                            stringResource(R.string.onboarding_save_error),
                            color = colors.error,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(top = 16.dp).semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                }
                Column(Modifier.fillMaxWidth().padding(horizontal = HannunSpacing.Screen).padding(top = 24.dp, bottom = 16.dp)) {
                    HannunButton(
                        stringResource(if (state.step == 2) R.string.onboarding_start else R.string.onboarding_continue),
                        onNext,
                        Modifier.fillMaxWidth(),
                        enabled = !state.saving,
                        trailingArrow = true,
                    )
                    val progress = stringResource(R.string.onboarding_step, state.step + 1, 3)
                    Row(
                        Modifier.fillMaxWidth().padding(16.dp).semantics {
                            contentDescription = progress
                            progressBarRangeInfo = ProgressBarRangeInfo((state.step + 1).toFloat(), 1f..3f, 1)
                        },
                        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                    ) {
                        repeat(3) { index ->
                            Box(
                                Modifier
                                    .width(if (index == state.step) 20.dp else 5.dp)
                                    .height(5.dp)
                                    .clip(CircleShape)
                                    .background(if (index == state.step) colors.primary else colors.border)
                                    .clearAndSetSemantics {},
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Instruction(
    number: Int,
    title: Int,
    body: Int,
) {
    val colors = LocalHannunPalette.current
    Row(Modifier.fillMaxWidth().padding(vertical = 22.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(
            stringResource(number),
            Modifier.widthIn(min = 28.dp),
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold,
            color = colors.largeAccent,
        )
        Column {
            Text(stringResource(title), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(body), style = MaterialTheme.typography.bodySmall, color = colors.muted)
        }
    }
}
