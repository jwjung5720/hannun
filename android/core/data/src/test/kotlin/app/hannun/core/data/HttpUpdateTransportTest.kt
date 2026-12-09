package app.hannun.core.data

import app.hannun.core.data.content.HttpUpdateTransport
import app.hannun.core.data.content.UpdateOffer
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(ContractRunner::class)
@Config(sdk = [35])
class HttpUpdateTransportTest {
    @Test
    fun `missing or mistyped offer fields are rejected as invalid content`() {
        listOf("{}", """{"schema_version":1,"min_app_version":1,"archive_url":false}""").forEach {
            response = it
            assertThrows(IllegalArgumentException::class.java) { runBlocking { transport().latest() } }
        }
    }

    @get:Rule val temporary = TemporaryFolder()
    private var response = """{"pack_version":"opaque-next","schema_version":1,"min_app_version":1,"archive_url":"https://cdn.example/pack.zip","size":3,"sha256":"${"0".repeat(
        64,
    )}"}"""
    private var requests = 0
    private val client =
        OkHttpClient
            .Builder()
            .addInterceptor { chain ->
                requests++
                Response
                    .Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(response.toResponseBody())
                    .build()
            }.build()

    private fun transport(url: String = "https://content.example/latest.json") = HttpUpdateTransport(url, client)

    @Test
    fun `a bounded HTTPS offer is parsed without sending learning data`(): Unit =
        runBlocking {
            transport().latest().version shouldBe "opaque-next"
            requests shouldBe 1
        }

    @Test
    fun `cleartext endpoints and embedded credentials are rejected before requesting`() {
        listOf("http://content.example/latest.json", "https://user:secret@content.example/latest.json").forEach {
            assertThrows(IllegalArgumentException::class.java) { transport(it) }
        }
        requests shouldBe 0
    }

    @Test
    fun `an oversized offer is rejected without parsing unbounded JSON`() {
        response = " ".repeat(65_537)
        assertThrows(IllegalArgumentException::class.java) { runBlocking { transport().latest() } }
    }

    @Test
    fun `a download cannot write more bytes than the offered archive size`() {
        response = "too many bytes"
        val file = temporary.newFile()
        val offer = UpdateOffer("next", 1, 1, "https://cdn.example/pack.zip", 3, "0".repeat(64))
        assertThrows(IllegalArgumentException::class.java) { runBlocking { transport().download(offer, file) {} } }
        (file.length() <= 3) shouldBe true
    }
}
