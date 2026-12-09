package app.hannun.app

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.hannun.core.designsystem.HannunButton
import app.hannun.core.designsystem.HannunSpacing
import app.hannun.core.designsystem.HannunToastHost
import app.hannun.core.designsystem.LocalHannunPalette
import app.hannun.core.domain.model.AnalyticsEvent
import app.hannun.core.domain.model.AudioClip
import app.hannun.core.domain.model.AudioStatus
import app.hannun.core.domain.model.SessionId
import app.hannun.core.domain.rules.SessionPlanner
import app.hannun.core.domain.usecase.FinalizeSession
import app.hannun.core.domain.usecase.GetHomeSummary
import app.hannun.core.domain.usecase.GetSessionResult
import app.hannun.core.domain.usecase.LoadSession
import app.hannun.core.domain.usecase.RateCard
import app.hannun.core.domain.usecase.RecoverSessions
import app.hannun.core.domain.usecase.ResumeSession
import app.hannun.core.domain.usecase.SkipCard
import app.hannun.core.domain.usecase.StartSession
import app.hannun.core.domain.usecase.UndoRating
import app.hannun.core.domain.usecase.reportAnalytics
import app.hannun.feature.challenge.ChallengeScreen
import app.hannun.feature.challenge.ChallengeViewModel
import app.hannun.feature.challenge.hasStartableLessons
import app.hannun.feature.glance.GlanceIntent
import app.hannun.feature.glance.GlanceScreen
import app.hannun.feature.glance.GlanceViewModel
import app.hannun.feature.home.HomeIntent
import app.hannun.feature.home.HomeScreen
import app.hannun.feature.home.HomeViewModel
import app.hannun.feature.home.LibraryState
import app.hannun.feature.home.MainNavigation
import app.hannun.feature.home.SignLibraryScreen
import app.hannun.feature.learn.LearnEffect
import app.hannun.feature.learn.LearnIntent
import app.hannun.feature.learn.LearnScreen
import app.hannun.feature.learn.LearnViewModel
import app.hannun.feature.learn.ReportContext
import app.hannun.feature.onboarding.OnboardingScreen
import app.hannun.feature.onboarding.OnboardingViewModel
import app.hannun.feature.passport.PassportIntent
import app.hannun.feature.passport.PassportScreen
import app.hannun.feature.passport.PassportViewModel
import app.hannun.feature.result.ResultEffect
import app.hannun.feature.result.ResultScreen
import app.hannun.feature.result.ResultViewModel
import app.hannun.feature.settings.ContactDialog
import app.hannun.feature.settings.PrivacyScreen
import app.hannun.feature.settings.SettingsScreen
import app.hannun.feature.settings.SettingsViewModel
import coil3.request.crossfade
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@Composable
fun HannunApp(container: AppContainer) {
    var startupContact by rememberSaveable { mutableStateOf(false) }
    val factory =
        remember(container) {
            viewModelFactory {
                initializer {
                    StartupViewModel(
                        container.settings,
                        RecoverSessions(container.learningStore, container.currentTime),
                        container.content,
                        CoroutineScope(SupervisorJob() + container.dispatchers.main),
                    )
                }
            }
        }
    val startup: StartupViewModel = viewModel(factory = factory)
    val state by startup.state.collectAsStateWithLifecycle()
    Surface(Modifier.fillMaxSize(), color = LocalHannunPalette.current.background) {
        when (val current = state) {
            StartupState.Loading ->
                CenteredContent {
                    CircularProgressIndicator()
                    Text(stringResource(R.string.startup_loading), style = MaterialTheme.typography.bodyMedium)
                }
            is StartupState.Failed ->
                StartupFailureContent(current.reason, startup::retry) { startupContact = true }
            else -> AppNavigation(container, state == StartupState.Home)
        }
    }
    if (startupContact) {
        ContactDialog(
            BuildConfig.VERSION_NAME,
            null,
            LocalConfiguration.current.resolveAppLanguage(),
            container.supportEmail,
            container.reportActions,
        ) {
            startupContact = false
        }
    }
}

@Composable
internal fun StartupFailureContent(
    reason: StartupFailure,
    onRetry: () -> Unit,
    onContact: () -> Unit,
) {
    CenteredContent {
        Text(stringResource(if (reason == StartupFailure.STORAGE) R.string.startup_storage_error else R.string.startup_content_error))
        HannunButton(stringResource(R.string.action_retry), onRetry)
        HannunButton(stringResource(R.string.startup_contact), onContact, prominent = false)
    }
}

@Composable
private fun AppNavigation(
    container: AppContainer,
    onboarded: Boolean,
) {
    val nav = rememberNavController()
    val initialRoute = remember { if (onboarded) "home" else "onboarding" }
    val snackbar = remember { SnackbarHostState() }
    val localeTag = LocalConfiguration.current.locales.toLanguageTags()
    LaunchedEffect(localeTag) { snackbar.currentSnackbarData?.dismiss() }
    val scope = rememberCoroutineScope()
    val currentEntry by nav.currentBackStackEntryAsState()
    val route = currentEntry?.destination?.route
    var homeNavigationEnabled by remember { mutableStateOf(false) }

    fun selectDestination(destination: String) {
        if (route == destination) return
        nav.navigate(destination) {
            popUpTo("home") { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) {
                NavHost(navController = nav, startDestination = initialRoute) {
                    composable("onboarding") { OnboardingRoute(container, nav) }
                    composable("introduction") { OnboardingRoute(container, nav, replay = true) }
                    composable("home") {
                        HomeRoute(container, nav, { selectDestination("library") }, { homeNavigationEnabled = it })
                    }
                    composable("settings") {
                        SettingsRoute(container, nav)
                    }
                    composable("library") {
                        LibraryRoute(container, { nav.popBackStack() })
                    }
                    composable("gallery") {
                        GalleryRoute(container) { nav.popBackStack("home", false) }
                    }
                    composable("challenge") {
                        ChallengeRoute(container) { nav.popBackStack("home", false) }
                    }
                    composable("glance") {
                        GlanceRoute(container) { nav.popBackStack("home", false) }
                    }
                    composable("passport") {
                        PassportRoute(container) { nav.popBackStack("home", false) }
                    }
                    composable("learn/{sessionId}") { entry ->
                        LearningRoute(container, nav, SessionId(requireNotNull(entry.arguments?.getString("sessionId")))) { message ->
                            scope.launch { snackbar.showSnackbar(message) }
                        }
                    }
                    composable("result/{sessionId}") { entry ->
                        ResultRoute(container, nav, SessionId(requireNotNull(entry.arguments?.getString("sessionId"))))
                    }
                    composable("privacy") {
                        PrivacyInformation { nav.popBackStack() }
                    }
                    installBuildRoutes(container, nav)
                }
            }
            if (route == "home" || route == "library" || route == "gallery") {
                MainNavigation(
                    route == "library",
                    { selectDestination("home") },
                    { selectDestination("library") },
                    route != "home" || homeNavigationEnabled,
                    onGallery = { selectDestination("gallery") },
                    gallerySelected = route == "gallery",
                )
            }
        }
        HannunToastHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }
}

@Composable
private fun LearningRoute(
    container: AppContainer,
    nav: NavHostController,
    sessionId: SessionId,
    onGlobalMessage: (String) -> Unit,
) {
    val accessibility = androidx.compose.runtime.rememberUpdatedState(androidx.compose.ui.platform.LocalAccessibilityManager.current)
    val language = LocalConfiguration.current.resolveAppLanguage()
    val factory =
        remember(container, sessionId, language) {
            viewModelFactory {
                initializer {
                    LearnViewModel(
                        sessionId,
                        container.content,
                        language,
                        LoadSession(container.learningStore),
                        RateCard(container.learningStore, container.currentTime),
                        UndoRating(container.learningStore, container.currentTime),
                        SkipCard(container.learningStore),
                        container.idGenerator,
                        CoroutineScope(SupervisorJob() + container.dispatchers.main),
                        answerStripDurationMillis = {
                            accessibility.value?.calculateRecommendedTimeoutMillis(
                                app.hannun.feature.learn.ANSWER_STRIP_DURATION_MS,
                                containsIcons = true,
                                containsText = true,
                                containsControls = true,
                            ) ?: app.hannun.feature.learn.ANSWER_STRIP_DURATION_MS
                        },
                        analytics = container.analytics,
                    )
                }
            }
        }
    val model: LearnViewModel = viewModel(key = "learn-${sessionId.value}", factory = factory)
    LaunchedEffect(model, language) { model.updateLanguage(language) }
    LaunchedEffect(model, container) {
        container.contentUpdater.state.collect { if (it is app.hannun.core.domain.model.ContentUpdateState.Updated) model.refreshContent() }
    }
    val learningSettings by container.settings.values.collectAsStateWithLifecycle(initialValue = null)
    val state by model.state.collectAsStateWithLifecycle()
    val audioPlayer = remember(container, sessionId) { container.createAudioPlayer() }
    val packVersion by produceState<String?>(null, container) {
        value = optionalReportVersion { container.content.version() }
    }
    val audio by audioPlayer.state.collectAsStateWithLifecycle()
    val telemetryScope = androidx.compose.runtime.rememberCoroutineScope()
    val currentLocale = androidx.compose.runtime.rememberUpdatedState(language)
    val audioSource = remember { mutableStateOf("card") }
    LaunchedEffect(audioPlayer, sessionId) {
        var previous =
            app.hannun.core.domain.model
                .AudioState()
        audioPlayer.state.collect { next ->
            if (next.status == AudioStatus.PLAYING &&
                next.cardId != null &&
                (previous.status != AudioStatus.PLAYING || previous.cardId != next.cardId)
            ) {
                telemetryScope.reportAnalytics(
                    container.analytics,
                    AnalyticsEvent(
                        "audio_played",
                        currentLocale.value,
                        mapOf(
                            "session_id" to sessionId.value,
                            "card_id" to next.cardId!!.value,
                            "source" to audioSource.value,
                        ),
                    ),
                )
            }
            previous = next
        }
    }
    DisposableEffect(audioPlayer) { onDispose { audioPlayer.close() } }
    val nextCard = state.stack.firstOrNull()
    LaunchedEffect(audioPlayer, nextCard?.id) {
        nextCard?.let { audioPlayer.prefetch(AudioClip(it.id, it.audio)) }
    }
    DisposableEffect(model) {
        val subscription = container.motion.observe { model.accept(LearnIntent.MotionChanged(it)) }
        onDispose { subscription.close() }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        audioPlayer.stop()
        model.accept(LearnIntent.Backgrounded)
    }
    LearnScreen(
        state,
        model::accept,
        container.images,
        container::imageModel,
        model.effects,
        onResult = { id ->
            nav.navigate("result/${Uri.encode(id.value)}") {
                popUpTo("learn/{sessionId}") { inclusive = true }
                launchSingleTop = true
            }
        },
        onHome = { nav.popBackStack("home", false) },
        onRetry = model::load,
        onGlobalMessage = onGlobalMessage,
        audio = audio,
        reportContext = ReportContext(BuildConfig.VERSION_NAME, packVersion, language.tag, container.supportEmail),
        showJapaneseReading = language == app.hannun.core.domain.model.AppLanguage.JA && learningSettings?.showJapaneseReading != false,
        reportActions = container.reportActions,
        onEffect = { effect ->
            when (effect) {
                LearnEffect.StopAudio -> audioPlayer.stop()
                is LearnEffect.PlayAudio -> {
                    val current = audioPlayer.state.value
                    if (current.status in setOf(AudioStatus.LOADING, AudioStatus.PLAYING)) {
                        audioPlayer.stop()
                    } else {
                        (listOfNotNull(state.front, state.strip?.card) + state.stack).firstOrNull { it.id == effect.cardId }?.let {
                            audioSource.value = if (state.strip?.card?.id == effect.cardId) "strip" else "card"
                            if (audioSource.value ==
                                "strip"
                            ) {
                                telemetryScope.reportAnalytics(
                                    container.analytics,
                                    AnalyticsEvent(
                                        "answer_strip_action",
                                        language,
                                        mapOf(
                                            "session_id" to sessionId.value,
                                            "card_id" to it.id.value,
                                            "action" to "listen",
                                        ),
                                    ),
                                )
                            }
                            audioPlayer.play(AudioClip(it.id, it.audio))
                        }
                    }
                }
                else -> Unit
            }
        },
    )
}

@Composable
private fun SettingsRoute(
    container: AppContainer,
    nav: NavHostController,
) {
    val language = LocalConfiguration.current.resolveAppLanguage()
    val factory =
        remember(container, language) {
            viewModelFactory {
                initializer {
                    SettingsViewModel(
                        container.settings,
                        container.content,
                        container.analytics,
                        container.progressResetter,
                        language,
                        CoroutineScope(SupervisorJob() + container.dispatchers.main),
                        container.appLanguageController,
                        container.contentUpdater,
                    )
                }
            }
        }
    val model: SettingsViewModel = viewModel(key = "settings", factory = factory)
    val state by model.state.collectAsStateWithLifecycle()
    var contact by rememberSaveable { mutableStateOf(false) }
    SettingsScreen(
        state,
        model::accept,
        BuildConfig.VERSION_NAME,
        { nav.popBackStack() },
        { nav.navigate("introduction") },
        { nav.navigate("privacy") },
        { contact = true },
        language,
        tools = { BuildToolsSection(container, nav) },
    )
    BackHandler(enabled = contact) { contact = false }
    if (contact) {
        ContactDialog(BuildConfig.VERSION_NAME, state.packVersion, language, container.supportEmail, container.reportActions) {
            contact =
                false
        }
    }
}

@Composable
private fun ResultRoute(
    container: AppContainer,
    nav: NavHostController,
    sessionId: SessionId,
) {
    val language = LocalConfiguration.current.resolveAppLanguage()
    val telemetryLanguage = androidx.compose.runtime.rememberUpdatedState(language)
    val factory =
        remember(container, sessionId, language) {
            viewModelFactory {
                initializer {
                    ResultViewModel(
                        sessionId,
                        container.content,
                        language,
                        GetSessionResult(container.learningStore, SessionPlanner(), container.currentTime),
                        FinalizeSession(container.learningStore, container.currentTime),
                        UndoRating(container.learningStore, container.currentTime),
                        StartSession(container.learningStore, SessionPlanner(), container.idGenerator, container.currentTime),
                        CoroutineScope(SupervisorJob() + container.dispatchers.main),
                        analytics = container.analytics,
                        telemetryLanguage = { telemetryLanguage.value },
                    )
                }
            }
        }
    val model: ResultViewModel = viewModel(key = "result-${sessionId.value}", factory = factory)
    val state by model.state.collectAsStateWithLifecycle()
    LaunchedEffect(model, nav) {
        model.effects.collect { effect ->
            when (effect) {
                ResultEffect.Home -> nav.popBackStack("home", false)
                is ResultEffect.Learn ->
                    nav.navigate("learn/${Uri.encode(effect.id.value)}") {
                        popUpTo("result/{sessionId}") { inclusive = true }
                        launchSingleTop = true
                    }
            }
        }
    }
    ResultScreen(state, model::accept)
}

@Composable
private fun HomeRoute(
    container: AppContainer,
    nav: NavHostController,
    onGuide: () -> Unit,
    onNavigationEnabled: (Boolean) -> Unit,
) {
    val language = LocalConfiguration.current.resolveAppLanguage()
    val telemetryLanguage = androidx.compose.runtime.rememberUpdatedState(language)
    val factory =
        remember(container, language) {
            viewModelFactory {
                initializer {
                    HomeViewModel(
                        container.settings,
                        container.content,
                        language,
                        GetHomeSummary(container.learningStore, SessionPlanner(), container.currentTime),
                        StartSession(container.learningStore, SessionPlanner(), container.idGenerator, container.currentTime),
                        ResumeSession(container.learningStore),
                        CoroutineScope(SupervisorJob() + container.dispatchers.main),
                        analytics = container.analytics,
                        telemetryLanguage = { telemetryLanguage.value },
                    )
                }
            }
        }
    val model: HomeViewModel = viewModel(key = "home", factory = factory)
    val state by model.state.collectAsStateWithLifecycle()
    SideEffect { onNavigationEnabled(!state.busy && !state.navigating) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { model.accept(HomeIntent.Refresh) }
    LaunchedEffect(model, nav) {
        model.effects.collect { effect -> nav.navigate("learn/${Uri.encode(effect.sessionId.value)}") { launchSingleTop = true } }
    }
    // The bundled catalog is draft-only today, so release builds hide the entry instead of opening an empty screen.
    val challengesReady by produceState(false, container, language) {
        value = container.challengeContent.hasStartableLessons(language)
    }
    // Recording needs one installed card; glance training needs four for its answer choices.
    val installedCards by produceState(0, container, language) {
        value =
            try {
                container.content
                    .catalog(language)
                    .cards.size
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                0
            }
    }
    val passportReady = installedCards > 0
    HomeScreen(
        state,
        model::accept,
        { nav.navigate("settings") },
        onGuide,
        onChallenge =
            if (container.showPausedFeatures &&
                challengesReady
            ) {
                ({ nav.navigate("challenge") { launchSingleTop = true } })
            } else {
                null
            },
        onPassport =
            if (container.showPausedFeatures && passportReady) {
                (
                    {
                        nav.navigate(
                            "passport",
                        ) { launchSingleTop = true }
                    }
                )
            } else {
                null
            },
        onGlance = if (installedCards >= 4) ({ nav.navigate("glance") { launchSingleTop = true } }) else null,
        onGallery = { nav.navigate("gallery") { launchSingleTop = true } },
    )
}

@Composable
private fun GlanceRoute(
    container: AppContainer,
    onExit: () -> Unit,
) {
    val language = LocalConfiguration.current.resolveAppLanguage()
    val context = androidx.compose.ui.platform.LocalContext.current
    val factory =
        remember(container) {
            viewModelFactory {
                initializer {
                    GlanceViewModel(
                        container.glance,
                        container.content,
                        container.idGenerator,
                        language,
                        CoroutineScope(SupervisorJob() + container.dispatchers.main),
                    )
                }
            }
        }
    // Language only relabels meanings, so it is not part of the key.
    val model: GlanceViewModel = viewModel(key = "glance", factory = factory)
    LaunchedEffect(model, language) { model.updateLanguage(language) }
    // A round interrupted by leaving the app is shown again rather than recorded with a wrong time.
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { model.accept(GlanceIntent.Interrupted) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { model.accept(GlanceIntent.Resumed) }
    val state by model.state.collectAsStateWithLifecycle()
    GlanceScreen(state, model::accept, onExit) { image, description, onLoaded, onFailed, modifier ->
        coil3.compose.AsyncImage(
            model =
                remember(container, context, image) {
                    coil3.request.ImageRequest
                        .Builder(context)
                        .data(container.imageModel(image))
                        .crossfade(false)
                        .build()
                },
            contentDescription = description,
            imageLoader = container.images,
            modifier = modifier,
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            onSuccess = { onLoaded() },
            onError = { onFailed() },
        )
    }
}

@Composable
private fun PassportRoute(
    container: AppContainer,
    onExit: () -> Unit,
) {
    val language = LocalConfiguration.current.resolveAppLanguage()
    val context = androidx.compose.ui.platform.LocalContext.current
    val factory =
        remember(container) {
            viewModelFactory {
                initializer {
                    PassportViewModel(
                        container.discoveries,
                        container.content,
                        container.idGenerator,
                        language,
                        CoroutineScope(SupervisorJob() + container.dispatchers.main),
                    )
                }
            }
        }
    val model: PassportViewModel = viewModel(key = "passport", factory = factory)
    LaunchedEffect(model, language) { model.updateLanguage(language) }
    val state by model.state.collectAsStateWithLifecycle()
    // One reused cache file; the import re-encodes it into private storage, so nothing accumulates.
    // The URI is created only when the camera is requested, so a provider failure cannot break the screen.
    var capture by rememberSaveable { mutableStateOf<String?>(null) }
    val camera =
        androidx.activity.compose.rememberLauncherForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts
                .TakePicture(),
        ) { taken -> capture?.takeIf { taken }?.let { model.accept(PassportIntent.PhotoPicked(it)) } }
    val picker =
        androidx.activity.compose.rememberLauncherForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts
                .PickVisualMedia(),
        ) { uri -> uri?.let { model.accept(PassportIntent.PhotoPicked(it.toString())) } }
    PassportScreen(
        state,
        model::accept,
        onExit,
        onTakePhoto = {
            try {
                val file = java.io.File(context.cacheDir, "camera/capture.jpg").apply { parentFile?.mkdirs() }
                val uri =
                    androidx.core.content.FileProvider
                        .getUriForFile(context, "${context.packageName}.photos", file)
                capture = uri.toString()
                camera.launch(uri)
            } catch (_: android.content.ActivityNotFoundException) {
                model.accept(PassportIntent.PhotoUnavailable)
            } catch (_: IllegalArgumentException) {
                model.accept(PassportIntent.PhotoUnavailable)
            }
        },
        onChoosePhoto = {
            try {
                picker.launch(
                    androidx.activity.result.PickVisualMediaRequest(
                        androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly,
                    ),
                )
            } catch (_: android.content.ActivityNotFoundException) {
                model.accept(PassportIntent.PhotoUnavailable)
            }
        },
        photo = { name, description, modifier ->
            val file = container.discoveryPhotos.file(name)
            if (file != null) {
                coil3.compose.AsyncImage(
                    model = file,
                    contentDescription = description,
                    imageLoader = container.images,
                    modifier =
                        modifier.clip(
                            androidx.compose.foundation.shape
                                .RoundedCornerShape(12.dp),
                        ),
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                )
            }
        },
    )
}

@Composable
private fun ChallengeRoute(
    container: AppContainer,
    onExit: () -> Unit,
) {
    val language = LocalConfiguration.current.resolveAppLanguage()
    val factory =
        remember(container) {
            viewModelFactory {
                initializer {
                    ChallengeViewModel(
                        container.challenges,
                        container.challengeContent,
                        container.idGenerator,
                        language,
                        CoroutineScope(SupervisorJob() + container.dispatchers.main),
                    )
                }
            }
        }
    // Language is display only: it is not part of the key, so a switch keeps the same challenge and answers.
    val model: ChallengeViewModel = viewModel(key = "challenge", factory = factory)
    LaunchedEffect(model, language) { model.updateLanguage(language) }
    val state by model.state.collectAsStateWithLifecycle()
    ChallengeScreen(state, model::accept, onExit)
}

@Composable
private fun LibraryRoute(
    container: AppContainer,
    onBack: () -> Unit,
) {
    val language = LocalConfiguration.current.resolveAppLanguage()
    var reload by rememberSaveable { mutableStateOf(0) }
    val settings by container.settings.values.collectAsStateWithLifecycle(
        initialValue =
            app.hannun.core.domain.model
                .AppSettings(),
    )
    val state by produceState(LibraryState(), container, language, reload) {
        value = LibraryState()
        value =
            try {
                LibraryState(cards = container.content.catalog(language).cards, loading = false)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                LibraryState(loading = false, error = true)
            }
    }
    val player = remember(container) { container.createAudioPlayer() }
    val audio by player.state.collectAsStateWithLifecycle()
    DisposableEffect(player) { onDispose { player.close() } }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { player.stop() }
    LaunchedEffect(language) { player.stop() }
    LaunchedEffect(container) {
        container.contentUpdater.state.collect {
            if (it is app.hannun.core.domain.model.ContentUpdateState.Updated) {
                player.stop()
                reload++
            }
        }
    }
    var copySucceeded by remember(language) { mutableStateOf<Boolean?>(null) }
    SignLibraryScreen(
        state.copy(showJapaneseReading = settings.showJapaneseReading),
        { reload++ },
        onBack,
        {
            copySucceeded = null
            player.play(AudioClip(it.card.id, it.card.audio))
        },
        {
            copySucceeded = null
            player.stop()
        },
        { copySucceeded = container.reportActions.copyDetails(it) },
        audio,
        container.images,
        container::imageModel,
        showBack = false,
        copySucceeded = copySucceeded,
    )
}

@Composable
internal fun PrivacyInformation(onBack: () -> Unit) {
    PrivacyScreen(onBack)
}

@Composable
private fun OnboardingRoute(
    container: AppContainer,
    nav: NavHostController,
    replay: Boolean = false,
) {
    val locale = androidx.compose.runtime.rememberUpdatedState(LocalConfiguration.current.resolveAppLanguage())
    val factory =
        remember(container, replay) {
            viewModelFactory {
                initializer {
                    val started = container.currentTime.now()
                    val scope = CoroutineScope(SupervisorJob() + container.dispatchers.main)
                    OnboardingViewModel(
                        container.settings,
                        scope,
                        replay,
                        onCompleted = {
                            scope.reportAnalytics(
                                container.analytics,
                                AnalyticsEvent(
                                    "onboarding_completed",
                                    locale.value,
                                    mapOf(
                                        "app_version" to BuildConfig.VERSION_NAME,
                                        "elapsed_ms" to
                                            java.time.Duration
                                                .between(
                                                    started,
                                                    container.currentTime.now(),
                                                ).toMillis()
                                                .coerceAtLeast(0)
                                                .toString(),
                                    ),
                                ),
                            )
                        },
                    )
                }
            }
        }
    val model: OnboardingViewModel = viewModel(factory = factory)
    val state by model.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.finished) {
        if (state.finished) {
            nav.navigate("home") {
                popUpTo(nav.graph.id) { inclusive = false }
                launchSingleTop = true
            }
        }
    }
    OnboardingScreen(state, model::next, model::back, model::skip, { nav.navigate("privacy") }, onRetry = model::load)
}

@Composable
private fun CenteredContent(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            Modifier
                .widthIn(max = HannunSpacing.MaximumWidth)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(HannunSpacing.Screen),
            verticalArrangement = Arrangement.spacedBy(HannunSpacing.Small),
            content = { content() },
        )
    }
}
