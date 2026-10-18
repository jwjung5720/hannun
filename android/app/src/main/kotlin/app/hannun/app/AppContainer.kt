package app.hannun.app

import android.content.Context
import app.hannun.core.audio.createSpeechAudioPlayer
import app.hannun.core.data.LearningDatabase
import app.hannun.core.data.RoomLearningStore
import app.hannun.core.data.SettingsStore
import app.hannun.core.data.content.AssetPackSource
import app.hannun.core.data.content.PackContentRepository
import app.hannun.core.data.content.PackLoader
import app.hannun.core.data.content.PackSource
import app.hannun.core.data.content.PackValidator
import app.hannun.core.domain.CurrentTime
import app.hannun.core.domain.port.AnalyticsTracker
import app.hannun.core.domain.port.AppDispatchers
import app.hannun.core.domain.port.AudioPlayer
import app.hannun.core.domain.port.ContentRepository
import app.hannun.core.domain.port.IdGenerator
import app.hannun.core.domain.port.LearningStore
import app.hannun.core.domain.port.Logger
import app.hannun.core.domain.port.NoopAnalyticsQueue
import app.hannun.core.domain.port.NoopLogger
import app.hannun.core.domain.port.ProgressResetter
import app.hannun.core.domain.port.ReportActions
import app.hannun.core.domain.usecase.ConsentAnalyticsTracker
import coil3.ImageLoader
import coil3.memory.MemoryCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import java.time.Clock

/**
 * Composition root: the single place where adapters are chosen for the domain ports.
 *
 * Plain constructor injection keeps the wiring explicit and compile-time checked without annotation
 * processing. Every port has a default production adapter and can be replaced from tests.
 */
class AppContainer(
    private val context: Context? = null,
    private val contentSource: PackSource? = null,
    val clock: Clock = DeviceClock(),
    val idGenerator: IdGenerator = UuidIdGenerator(),
    val dispatchers: AppDispatchers = DefaultAppDispatchers(),
    val logger: Logger = NoopLogger,
    private val audioFactory: (() -> AudioPlayer)? = null,
    val supportEmail: String? = null,
) {
    val currentTime: CurrentTime = CurrentTime(clock)
    val reportActions: ReportActions by lazy { AndroidReportActions(requireNotNull(context)) }

    // Context is unnecessary for pure JVM adapter tests. Persistence is created lazily for features.
    private val database by lazy { LearningDatabase.open(requireNotNull(context)) }
    private val roomStore by lazy { RoomLearningStore(database, logger) }
    val learningStore: LearningStore get() = roomStore
    val progressResetter: ProgressResetter get() = roomStore
    val analytics: AnalyticsTracker by lazy { ConsentAnalyticsTracker(settings, NoopAnalyticsQueue) }
    internal val appLanguageController by lazy {
        AndroidAppLanguageController(settings, dispatchers, logger, SystemAppLanguagePlatform(requireNotNull(context)))
    }
    val settings: SettingsStore by lazy {
        SettingsStore.open(requireNotNull(context), CoroutineScope(SupervisorJob() + dispatchers.io))
    }
    val content: ContentRepository by lazy {
        PackContentRepository(
            PackLoader(
                contentSource ?: AssetPackSource(requireNotNull(context).assets),
                PackValidator(appVersion = BuildConfig.VERSION_CODE, strictLocales = false),
                dispatchers.io,
            ),
        ) { _, language -> logger.warn("ContentRepository") { "l10n_fallback locale=${language.tag}" } }
    }

    val images: ImageLoader by lazy {
        val appContext = requireNotNull(context).applicationContext
        ImageLoader
            .Builder(appContext)
            .memoryCache {
                MemoryCache.Builder().maxSizePercent(appContext, 0.25).build()
            }.build()
    }

    internal val motion by lazy {
        DeviceMotionSettings(requireNotNull(context).contentResolver, android.os.Handler(android.os.Looper.getMainLooper()))
    }

    fun imageModel(path: String): String = imageModelForBuild("file:///android_asset/content/base/$path")

    fun createAudioPlayer(): AudioPlayer = audioFactory?.invoke() ?: createSpeechAudioPlayer(requireNotNull(context), dispatchers.io)

    suspend fun resetProgress() = roomStore.resetProgress()
}
