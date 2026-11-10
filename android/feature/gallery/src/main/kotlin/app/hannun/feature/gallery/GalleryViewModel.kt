package app.hannun.feature.gallery

import androidx.lifecycle.ViewModel
import app.hannun.core.domain.result.DomainResult
import app.hannun.core.domain.usecase.GalleryError
import app.hannun.core.domain.usecase.SignGallery
import app.hannun.core.domain.usecase.TranslateSignText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class GalleryViewModel(
    private val gallery: SignGallery,
    private val scope: CoroutineScope,
    private val translateText: TranslateSignText? = null,
) : ViewModel(scope) {
    private val mutableState = MutableStateFlow(GalleryState(canTranslate = translateText != null))
    val state: StateFlow<GalleryState> = mutableState
    private var retry: (suspend () -> Unit)? = null
    private var pendingCapture: String? = null
    private var pendingSelection: String? = null
    private var translationJob: Job? = null
    private var translationAttempt = 0L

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
            is GalleryIntent.Translate -> translate(intent)
            is GalleryIntent.SelectLine -> select(intent)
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
        clearTranslation()
        when (val read = gallery.read(photo)) {
            is DomainResult.Ok -> reload()
            is DomainResult.Err -> fail(read.error) { read(photo) }
        }
    }

    // Selection is a small write; it keeps the screen interactive so several boxes can be tapped quickly.
    private fun select(intent: GalleryIntent.SelectLine) {
        scope.launch {
            when (val changed = gallery.select(intent.photo, intent.line, intent.selected)) {
                is DomainResult.Ok ->
                    mutableState.value =
                        state.value.copy(photos = state.value.photos.map { if (it.photo == intent.photo) changed.value else it })
                is DomainResult.Err -> fail(changed.error)
            }
        }
    }

    private suspend fun delete(photo: String) {
        clearTranslation()
        when (val deleted = gallery.delete(photo)) {
            is DomainResult.Ok -> reload()
            is DomainResult.Err -> fail(deleted.error) { delete(photo) }
        }
    }

    private fun clearTranslation() {
        translationAttempt++
        translationJob?.cancel()
        translationJob = null
        mutableState.value = state.value.copy(translation = GalleryTranslation())
    }

    private fun translate(request: GalleryIntent.Translate) {
        val useCase = translateText ?: return
        if (state.value.photos.none { it.photo == request.photo }) return
        if (state.value.translation.busy && state.value.translation.request == request) return
        clearTranslation()
        val attempt = translationAttempt
        mutableState.value = state.value.copy(translation = GalleryTranslation(request, busy = true))
        translationJob =
            scope.launch {
                val result = useCase(request.text, request.language, request.allowDownload)
                if (attempt != translationAttempt || state.value.photos.none { it.photo == request.photo }) return@launch
                mutableState.value =
                    state.value.copy(
                        translation = GalleryTranslation(request, result = result.valueOrNull(), error = result.errorOrNull()),
                    )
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
