package app.hannun.app

import android.content.Context
import app.hannun.core.audio.createSpeechAudioPlayer
import app.hannun.core.data.LearningDatabase
import app.hannun.core.data.RoomLearningStore
import app.hannun.core.data.SettingsStore
import app.hannun.core.data.content.AssetPackSource
import app.hannun.core.data.content.ContentUpdateService
import app.hannun.core.data.content.ContentUpdateWorkerFactory
import app.hannun.core.data.content.HttpUpdateTransport
import app.hannun.core.data.content.InstalledContentRepository
import app.hannun.core.data.content.InstalledPackStore
import app.hannun.core.data.content.PackSource
import app.hannun.core.data.content.PackValidator
import app.hannun.core.data.content.scheduleContentUpdates
import app.hannun.core.domain.CurrentTime
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.ContentCatalog
import app.hannun.core.domain.model.LocalizedCard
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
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
    private val contentUpdateEndpoint: String? = null,
    private val contentDecorator: (ContentRepository) -> ContentRepository = { it },
    // Sign challenges and the passport are paused (thin draft content, overlaps the gallery); tests can still reach them.
    val showPausedFeatures: Boolean = false,
) {
    val currentTime: CurrentTime = CurrentTime(clock)
    val reportActions: ReportActions by lazy { AndroidReportActions(requireNotNull(context)) }

    // Context is unnecessary for pure JVM adapter tests. Persistence is created lazily for features.
    private val database by lazy { LearningDatabase.open(requireNotNull(context)) }
    private val roomStore by lazy { RoomLearningStore(database, logger) }
    val learningStore: LearningStore get() = roomStore
    val challengeStore: app.hannun.core.domain.port.ChallengeStore by lazy {
        app.hannun.core.data
            .RoomChallengeStore(database, logger)
    }
    val challengeContent: app.hannun.core.domain.port.ChallengeContentRepository by lazy {
        app.hannun.core.data.challenge.BundledChallengeRepository(
            requireNotNull(context).assets,
            dispatchers.io,
            previewsAllowed = BuildConfig.DEBUG,
        )
    }
    val challenges by lazy {
        app.hannun.core.domain.usecase
            .ChallengeEngine(challengeStore, challengeContent, idGenerator, currentTime)
    }
    val discoveryPhotos by lazy {
        app.hannun.core.data
            .AndroidDiscoveryPhotos(requireNotNull(context), dispatchers.io, idGenerator)
    }
    val discoveries by lazy {
        app.hannun.core.domain.usecase.DiscoveryBook(
            app.hannun.core.data
                .RoomDiscoveryStore(database, logger),
            discoveryPhotos,
            currentTime,
            logger,
            reader = MlKitSignTextReader(requireNotNull(context), discoveryPhotos::file, dispatchers.io),
            gallery = gallery,
        )
    }
    val galleryPhotos by lazy {
        app.hannun.core.data
            .AndroidGalleryPhotos(requireNotNull(context), discoveryPhotos, dispatchers.io)
    }
    val signTranslation by lazy {
        app.hannun.core.domain.usecase
            .TranslateSignText(MlKitSignTranslator(requireNotNull(context)))
    }
    val gallery by lazy {
        app.hannun.core.domain.usecase.SignGallery(
            app.hannun.core.data
                .RoomGalleryStore(database, logger),
            galleryPhotos,
            discoveryPhotos,
            currentTime,
            reader = MlKitSignTextReader(requireNotNull(context), galleryPhotos::file, dispatchers.io),
        )
    }
    val glance by lazy {
        app.hannun.core.domain.usecase.GlanceTraining(
            app.hannun.core.data
                .RoomGlanceStore(database, logger),
            currentTime,
        )
    }
    val progressResetter: ProgressResetter get() = roomStore
    val analytics: AnalyticsTracker by lazy { ConsentAnalyticsTracker(settings, NoopAnalyticsQueue) }
    internal val appLanguageController by lazy {
        AndroidAppLanguageController(settings, dispatchers, logger, SystemAppLanguagePlatform(requireNotNull(context)))
    }
    val settings: SettingsStore by lazy {
        SettingsStore.open(requireNotNull(context), CoroutineScope(SupervisorJob() + dispatchers.io))
    }
    private val packRoot by lazy { File(requireNotNull(context).applicationInfo.dataDir, "files/packs") }
    private val packs by lazy {
        InstalledPackStore(
            packRoot,
            contentSource ?: AssetPackSource(requireNotNull(context).assets),
            PackValidator(BuildConfig.VERSION_CODE, strictLocales = false),
            dispatchers.io,
            idGenerator,
        )
    }
    private val initialization = Mutex()
    private var initialized = false

    suspend fun prepareContent() =
        initialization.withLock {
            if (!initialized) {
                app.hannun.core.domain.usecase
                    .RecoverSessions(learningStore, currentTime)(packs.presentVersions())
                val protected = learningStore.transaction { tx -> setOfNotNull(tx.openSession()?.packVersion) }
                packs.recover(protected)
                packs.active()
                initialized = true
                if (contentUpdateEndpoint != null) scheduleContentUpdates(requireNotNull(context))
            }
        }

    val contentUpdater by lazy {
        ContentUpdateService(
            packs,
            contentUpdateEndpoint?.let { HttpUpdateTransport(it) },
            File(requireNotNull(context).applicationInfo.dataDir, "cache/content-downloads"),
            BuildConfig.VERSION_CODE,
            dispatchers.io,
            idGenerator,
        )
    }
    val contentWorkerFactory by lazy { ContentUpdateWorkerFactory(contentUpdater, ::prepareContent) }
    val content: ContentRepository by lazy {
        val repository =
            contentDecorator(
                InstalledContentRepository(
                    packs,
                ) { _, language -> logger.warn("ContentRepository") { "l10n_fallback locale=${language.tag}" } },
            )
        object : ContentRepository {
            override suspend fun version(): String {
                prepareContent()
                return repository.version()
            }

            override suspend fun cards(language: AppLanguage): List<LocalizedCard> = catalog(language).cards

            override suspend fun catalog(
                language: AppLanguage,
                version: String?,
            ): ContentCatalog {
                prepareContent()
                return repository.catalog(language, version)
            }
        }
    }

    val images: ImageLoader by lazy {
        val appContext = requireNotNull(context).applicationContext
        ImageLoader
            .Builder(appContext)
            .memoryCache {
                MemoryCache.Builder().maxSizePercent(appContext, 0.25).build()
            }.build()
    }

    /** App-private photos are sanitized JPEGs; keep their decoder separate from bundled content. */
    val galleryImages: ImageLoader by lazy {
        images.newBuilder().components { add(coil3.decode.BitmapFactoryDecoder.Factory()) }.build()
    }

    internal val motion by lazy {
        DeviceMotionSettings(requireNotNull(context).contentResolver, android.os.Handler(android.os.Looper.getMainLooper()))
    }

    fun imageModel(path: String): String =
        imageModelForBuild(if (path.startsWith("file:")) path else "file:///android_asset/content/base/$path")

    fun createAudioPlayer(): AudioPlayer = audioFactory?.invoke() ?: createSpeechAudioPlayer(requireNotNull(context), dispatchers.io)

    suspend fun resetProgress() = roomStore.resetProgress()
}
