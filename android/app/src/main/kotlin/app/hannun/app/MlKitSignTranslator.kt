package app.hannun.app

import android.content.Context
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.TranslationModelRequired
import app.hannun.core.domain.port.SignTranslator
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal interface TranslationBackend : AutoCloseable {
    suspend fun isReady(): Boolean

    suspend fun download()

    suspend fun translate(text: String): String
}

/** Requests are explicit, downloads use Wi-Fi, and text is translated locally. */
internal class MlKitSignTranslator(
    private val backend: (AppLanguage) -> TranslationBackend,
) : SignTranslator {
    constructor(context: Context) : this({ language ->
        MlKitSignTextReader.initializeOnce(context.applicationContext)
        GoogleTranslationBackend(language)
    })

    override suspend fun translate(
        text: String,
        language: AppLanguage,
        allowDownload: Boolean,
    ): String =
        backend(language).use { client ->
            withTimeoutOrNull(120_000L) {
                if (!client.isReady()) {
                    if (!allowDownload) throw TranslationModelRequired()
                    client.download()
                }
                client.translate(text)
            } ?: error("Translation timed out")
        }
}

private class GoogleTranslationBackend(
    language: AppLanguage,
) : TranslationBackend {
    private val target = if (language == AppLanguage.JA) TranslateLanguage.JAPANESE else TranslateLanguage.ENGLISH
    private val client =
        Translation.getClient(
            TranslatorOptions
                .Builder()
                .setSourceLanguage(TranslateLanguage.KOREAN)
                .setTargetLanguage(target)
                .build(),
        )

    override suspend fun isReady(): Boolean {
        val manager = RemoteModelManager.getInstance()
        for (language in setOf(TranslateLanguage.KOREAN, target) - TranslateLanguage.ENGLISH) {
            if (!manager.isModelDownloaded(TranslateRemoteModel.Builder(language).build()).awaitTranslationTask()) return false
        }
        return true
    }

    override suspend fun download() {
        client.downloadModelIfNeeded(DownloadConditions.Builder().requireWifi().build()).awaitTranslationTask()
    }

    override suspend fun translate(text: String): String = client.translate(text).awaitTranslationTask()

    override fun close() = client.close()
}

private suspend fun <T> Task<T>.awaitTranslationTask(): T =
    suspendCancellableCoroutine { continuation ->
        addOnSuccessListener { if (continuation.isActive) continuation.resume(it) }
        addOnFailureListener { if (continuation.isActive) continuation.resumeWithException(it) }
        addOnCanceledListener { continuation.cancel() }
    }
