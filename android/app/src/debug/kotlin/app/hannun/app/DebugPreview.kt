package app.hannun.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.hannun.core.designsystem.HannunTextButton
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.Category
import app.hannun.core.domain.model.CategoryFilter
import app.hannun.core.domain.model.Session
import app.hannun.core.domain.model.SessionId
import app.hannun.core.domain.model.SessionMode
import app.hannun.core.domain.model.SessionStatus
import app.hannun.core.domain.rules.SessionRules
import app.hannun.core.domain.usecase.SessionResult
import app.hannun.feature.learn.CardUi
import app.hannun.feature.learn.LearnReducer
import app.hannun.feature.learn.LearnScreen
import app.hannun.feature.onboarding.OnboardingScreen
import app.hannun.feature.onboarding.OnboardingState
import app.hannun.feature.result.ResultScreen
import app.hannun.feature.result.ResultState
import java.time.Instant

@Composable
internal fun DebugPreview(
    screen: String,
    container: AppContainer,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    val korean = stringResource(R.string.tools_sample_korean)
    val meaning = stringResource(R.string.tools_sample_meaning)
    val sample =
        remember(
            korean,
            meaning,
        ) { CardUi(CardId("restroom"), Category.DAILY, korean, meaning, "images/restroom.webp", "audio/restroom.ogg") }
    val session =
        remember {
            Session(
                SessionId("preview"),
                "preview",
                SessionMode.PRACTICE,
                CategoryFilter.All,
                listOf(CardId("restroom")),
                emptySet(),
                SessionStatus.ACTIVE,
                null,
                Instant.EPOCH,
                null,
            )
        }
    Column(Modifier.fillMaxSize()) {
        HannunTextButton(stringResource(R.string.tools_close_preview), onClose)
        Box(Modifier.weight(1f)) {
            when (screen) {
                "learn" ->
                    LearnScreen(LearnReducer(listOf(sample)).initial(SessionRules.view(session, emptyList())).state, {
                    }, container.images, container::imageModel)
                "result" ->
                    ResultScreen(
                        ResultState(
                            SessionResult(SessionRules.view(session.copy(status = SessionStatus.COMPLETED), emptyList()), 0, emptyList()),
                        ),
                        {
                            onClose()
                        },
                    )
                else -> {
                    var step by remember { mutableStateOf(0) }
                    OnboardingScreen(OnboardingState(step, loading = false), {
                        if (step <
                            2
                        ) {
                            step++
                        } else {
                            onClose()
                        }
                    }, { if (step > 0) step-- else onClose() }, onClose, onClose)
                }
            }
        }
    }
}
