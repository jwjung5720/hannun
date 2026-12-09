package app.hannun.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.hannun.core.designsystem.HannunTextButton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

internal data class DebugOptions(
    val days: Long = 0,
    val photoFailures: Boolean = false,
    val inkTheme: Boolean = BuildConfig.HANNUN_INK_THEME,
)

internal object DebugTools {
    val clock = DebugClock(DeviceClock())
    private val mutableOptions = MutableStateFlow(DebugOptions())
    val options: StateFlow<DebugOptions> = mutableOptions

    fun setDays(days: Long) {
        clock.setDayOffset(days)
        mutableOptions.value = options.value.copy(days = days)
    }

    fun photos(fail: Boolean) {
        mutableOptions.value = options.value.copy(photoFailures = fail)
    }

    fun ink(enabled: Boolean) {
        mutableOptions.value = options.value.copy(inkTheme = enabled)
    }
}

@Composable
internal fun DebugMenu(
    container: AppContainer,
    onPreview: (String) -> Unit,
) {
    val options by DebugTools.options.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.tools_title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.tools_detail), style = MaterialTheme.typography.bodySmall)
        Text(stringResource(R.string.tools_date, container.currentTime.today().toString(), options.days))
        HannunTextButton(stringResource(R.string.tools_next_day), { DebugTools.setDays(options.days + 1) })
        HannunTextButton(stringResource(R.string.tools_reset_date), { DebugTools.setDays(0) })
        val photoLabel = stringResource(R.string.tools_photo_failure)
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(photoLabel, Modifier.weight(1f))
            Switch(options.photoFailures, DebugTools::photos, Modifier.semantics { contentDescription = photoLabel })
        }
        val inkLabel = stringResource(R.string.tools_ink)
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(inkLabel, Modifier.weight(1f))
            Switch(options.inkTheme, DebugTools::ink, Modifier.semantics { contentDescription = inkLabel })
        }
        HannunTextButton(stringResource(R.string.tools_preview_sign), { onPreview("learn") })
        HannunTextButton(stringResource(R.string.tools_preview_result), { onPreview("result") })
        HannunTextButton(stringResource(R.string.tools_preview_intro), { onPreview("onboarding") })
    }
}
