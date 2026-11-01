package app.hannun.feature.gallery

import androidx.lifecycle.ViewModel
import app.hannun.core.domain.result.DomainResult
import app.hannun.core.domain.usecase.GalleryError
import app.hannun.core.domain.usecase.SignGallery
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class GalleryViewModel(
    private val gallery: SignGallery,
    private val scope: CoroutineScope,
) : ViewModel(scope) {
    private val mutableState = MutableStateFlow(GalleryState())
    val state: StateFlow<GalleryState> = mutableState
    private var retry: (suspend () -> Unit)? = null
    private var pendingCapture: String? = null
    private var pendingSelection: String? = null

    init {
        launchAction { reload() }
    }

    fun accept(intent: GalleryIntent) {
        if (state.value.busy) {
            if (state.value.loading && intent is GalleryIntent.AddPhoto) pendingCapture = intent.source
            return
        }
        when (intent) {
            is GalleryIntent.AddPhoto -> launchAction { capture(intent.source) }
            is GalleryIntent.Read -> launchAction { read(intent.photo) }
            is GalleryIntent.Delete -> launchAction { delete(intent.photo) }
            GalleryIntent.Refresh -> launchAction { reload() }
            GalleryIntent.PhotoUnavailable -> fail(GalleryError.PHOTO)
            GalleryIntent.Retry -> retry?.let(::launchAction)
        }
    }

    private suspend fun capture(source: String) {
        when (val saved = gallery.capture(source)) {
            is DomainResult.Ok -> {
                pendingSelection = saved.value.photo
                reload()
            }
            is DomainResult.Err -> fail(saved.error) { capture(source) }
        }
    }

    private suspend fun read(photo: String) {
        when (val read = gallery.read(photo)) {
            is DomainResult.Ok -> reload()
            is DomainResult.Err -> fail(read.error) { read(photo) }
        }
    }

    private suspend fun delete(photo: String) {
        when (val deleted = gallery.delete(photo)) {
            is DomainResult.Ok -> reload()
            is DomainResult.Err -> fail(deleted.error) { delete(photo) }
        }
    }

    private suspend fun reload() {
        when (val result = gallery.list()) {
            is DomainResult.Ok -> {
                retry = null
                mutableState.value =
                    state.value.copy(
                        photos = result.value,
                        loading = false,
                        canRead = gallery.canRead,
                        error = null,
                        canRetry = false,
                        latestPhoto = pendingSelection?.takeIf { name -> result.value.any { it.photo == name } } ?: state.value.latestPhoto,
                    )
                pendingSelection = null
            }
            is DomainResult.Err -> fail(result.error) { reload() }
        }
    }

    private fun launchAction(action: suspend () -> Unit) {
        mutableState.value = state.value.copy(busy = true)
        scope.launch {
            try {
                action()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                fail(GalleryError.STORAGE) { reload() }
            } finally {
                mutableState.value = state.value.copy(busy = false, loading = false)
                pendingCapture?.let { source ->
                    pendingCapture = null
                    accept(GalleryIntent.AddPhoto(source))
                }
            }
        }
    }

    private fun fail(
        error: GalleryError,
        again: (suspend () -> Unit)? = null,
    ) {
        retry = again
        mutableState.value = state.value.copy(error = error, canRetry = again != null)
    }
}
