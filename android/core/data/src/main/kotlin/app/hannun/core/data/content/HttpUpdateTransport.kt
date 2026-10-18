package app.hannun.core.data.content

import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Public HTTPS GETs only; redirects, cookies and authentication are intentionally absent. */
class HttpUpdateTransport(
    endpoint: String,
    client: OkHttpClient = OkHttpClient(),
) : UpdateTransport {
    private val endpoint = secureUrl(endpoint)
    private val client =
        client
            .newBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .callTimeout(300, TimeUnit.SECONDS)
            .build()

    override suspend fun latest(): UpdateOffer =
        request(endpoint) { response ->
            val output = ByteArrayOutputStream()
            copyBounded(response, output, 65_536) {}
            val json = strictPackJson(output.toByteArray(), "update offer")

            fun number(name: String): Long {
                val value = json.opt(name)
                require(value is Int || value is Long)
                return (value as Number).toLong()
            }

            fun text(name: String): String = requireNotNull(json.opt(name) as? String) { "Invalid offer field" }
            val schema = number("schema_version")
            val minimum = number("min_app_version")
            require(schema in 1..Int.MAX_VALUE && minimum in 1..Int.MAX_VALUE)
            val url = secureUrl(text("archive_url"))
            UpdateOffer(text("pack_version"), schema.toInt(), minimum.toInt(), url.toString(), number("size"), text("sha256"))
        }

    override suspend fun download(
        offer: UpdateOffer,
        destination: File,
        progress: (Int) -> Unit,
    ) {
        require(offer.size in 1..SafePackArchive.MAX_ARCHIVE)
        request(secureUrl(offer.archiveUrl)) { response ->
            destination.outputStream().use { copyBounded(response, it, offer.size, progress) }
        }
    }

    private suspend fun <T> request(
        url: HttpUrl,
        read: (Response) -> T,
    ): T =
        suspendCancellableCoroutine { continuation ->
            val call =
                client.newCall(
                    Request
                        .Builder()
                        .url(url)
                        .get()
                        .build(),
                )
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(
                object : Callback {
                    override fun onFailure(
                        call: Call,
                        e: IOException,
                    ) {
                        if (continuation.isActive) continuation.resumeWithException(e)
                    }

                    override fun onResponse(
                        call: Call,
                        response: Response,
                    ) {
                        try {
                            response.use {
                                if (!continuation.isActive) return
                                if (!it.isSuccessful) throw IOException("Content HTTP ${it.code}")
                                secureUrl(it.request.url.toString())
                                val result = read(it)
                                if (continuation.isActive) continuation.resume(result)
                            }
                        } catch (failure: Exception) {
                            if (continuation.isActive) continuation.resumeWithException(failure)
                        }
                    }
                },
            )
        }

    private fun copyBounded(
        response: Response,
        output: OutputStream,
        maximum: Long,
        progress: (Int) -> Unit,
    ) {
        val body = response.body
        require(body.contentLength() <= maximum)
        body.byteStream().use { input ->
            val buffer = ByteArray(8192)
            var total = 0L
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                require(total + count <= maximum) { "Response exceeds offered size" }
                output.write(buffer, 0, count)
                total += count
                progress((total * 100 / maximum).toInt())
            }
        }
    }

    private fun secureUrl(value: String): HttpUrl =
        value.toHttpUrl().also {
            require(it.isHttps && it.username.isEmpty() && it.password.isEmpty() && it.fragment == null)
        }
}
