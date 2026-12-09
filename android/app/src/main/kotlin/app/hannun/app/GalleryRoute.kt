package app.hannun.app

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.hannun.feature.gallery.GalleryIntent
import app.hannun.feature.gallery.GalleryScreen
import app.hannun.feature.gallery.GalleryViewModel
import coil3.compose.AsyncImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import java.io.File
import app.hannun.feature.gallery.R as GalleryR

@Composable
internal fun GalleryRoute(
    container: AppContainer,
    onExit: () -> Unit,
) {
    val context = LocalContext.current
    val factory =
        remember(container) {
            viewModelFactory {
                initializer {
                    GalleryViewModel(
                        container.gallery,
                        CoroutineScope(SupervisorJob() + container.dispatchers.main),
                        container.signTranslation,
                    )
                }
            }
        }
    val model: GalleryViewModel = viewModel(key = "gallery", factory = factory)
    val state by model.state.collectAsStateWithLifecycle()
    // Re-entering a saved navigation destination reuses its ViewModel but must refresh its photos.
    LaunchedEffect(model) { model.accept(GalleryIntent.Refresh) }
    var capture by rememberSaveable { mutableStateOf<String?>(null) }
    val camera =
        rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
            if (taken) capture?.let { model.accept(GalleryIntent.AddPhoto(it)) }
        }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            uri?.let { model.accept(GalleryIntent.AddPhoto(it.toString())) }
        }
    GalleryScreen(
        state,
        model::accept,
        onExit,
        onTakePhoto = {
            try {
                val file = File(context.cacheDir, "camera/gallery-capture.jpg").apply { parentFile?.mkdirs() }
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.photos", file)
                capture = uri.toString()
                camera.launch(uri)
            } catch (
                _: ActivityNotFoundException,
            ) {
                model.accept(GalleryIntent.PhotoUnavailable)
            } catch (
                _: IllegalArgumentException,
            ) {
                model.accept(GalleryIntent.PhotoUnavailable)
            }
        },
        onChoosePhoto = {
            try {
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            } catch (
                _: ActivityNotFoundException,
            ) {
                model.accept(GalleryIntent.PhotoUnavailable)
            }
        },
        image = { name, description, fit, modifier ->
            val file = container.galleryPhotos.file(name)
            var failed by remember(name, file) { mutableStateOf(false) }
            var loaded by remember(name, file) { mutableStateOf(false) }
            if (file == null || failed) {
                Box(modifier, contentAlignment = Alignment.Center) { Text(stringResource(GalleryR.string.gallery_missing)) }
            } else {
                AsyncImage(
                    remember(context, file, fit) {
                        coil3.request.ImageRequest
                            .Builder(context)
                            .data(file)
                            .apply {
                                // The source is bounded to 1600px; retain its pixels when magnifying text.
                                if (fit) size(coil3.size.Size.ORIGINAL)
                            }.build()
                    },
                    description,
                    container.galleryImages,
                    modifier.fillMaxSize().testTag(if (loaded) "gallery-loaded-$name" else "gallery-loading-$name"),
                    contentScale = if (fit) ContentScale.Fit else ContentScale.Crop,
                    onError = { failed = true },
                    onSuccess = { loaded = true },
                )
            }
        },
    )
}
