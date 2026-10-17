package app.hannun.core.data

import android.graphics.Bitmap
import app.hannun.core.data.content.PackSource
import app.hannun.core.data.content.PackValidationException
import app.hannun.core.data.content.PackValidator
import io.kotest.matchers.shouldBe
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.security.MessageDigest

@RunWith(ContractRunner::class)
@Config(sdk = [35])
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
class ContentValidationTest {
    private val content =
        JSONObject(
            """{"id":"restroom","revision":1,"category":"DAILY","korean_text":"화장실",
        "image":"images/restroom.webp","audio":"audio/restroom.ogg","focus":[0.1,0.2,0.7,0.3],
        "l10n":{"en":{"meaning":"Restroom","context":"Follow this sign.","phrase":{"ko":"화장실 어디예요?","text":"Where is it?"},
        "alt":"Lettering on a sign.","status":"published","reviewed_by":"test-reviewer","reviewed_at":"2026-10-17"}}}""",
        )

    private fun pack(
        changeCard: (JSONObject) -> Unit = {},
        changeManifest: (JSONObject) -> Unit = {},
    ): MutableMap<String, ByteArray> {
        val card = JSONObject(content.toString()).also(changeCard)
        val image =
            ByteArrayOutputStream()
                .also {
                    Bitmap.createBitmap(4, 3, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.WEBP_LOSSLESS, 90, it)
                }.toByteArray()
        val files =
            mutableMapOf(
                "cards.json" to JSONObject().put("cards", JSONArray().put(card)).toString().toByteArray(),
                "images/restroom.webp" to image,
                "audio/restroom.ogg" to "OggStest-fixture".toByteArray(),
            )
        val entries = JSONObject()
        files.forEach { (path, bytes) ->
            entries.put(path, JSONObject().put("size", bytes.size).put("sha256", digest(bytes)))
        }
        val manifest =
            JSONObject()
                .put("schema_version", 1)
                .put("pack_version", "test-1")
                .put("min_app_version", 1)
                .put("locales", JSONArray().put("en"))
                .put("files", entries)
                .put("withdrawn", JSONArray())
        changeManifest(manifest)
        files["manifest.json"] = manifest.toString().toByteArray()
        return files
    }

    private fun digest(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun validate(
        files: Map<String, ByteArray>,
        previous: Map<String, Int> = emptyMap(),
    ) = PackValidator(appVersion = 1).validate(
        object : PackSource {
            override fun read(
                path: String,
                limit: Long,
            ): ByteArray =
                requireNotNull(files[path]) { "missing $path" }.also {
                    require(it.size <= limit)
                }
        },
        previousRevisions = previous,
    )

    private fun rejected(
        files: Map<String, ByteArray>,
        field: String,
    ) {
        val failure = runCatching { validate(files) }.exceptionOrNull()
        (failure is PackValidationException) shouldBe true
        requireNotNull(failure).message!!.contains(field) shouldBe true
    }

    @Test
    fun `CNT-01 valid pack loads cards and manifest`() {
        val result = validate(pack())
        result.cards
            .single()
            .id.value shouldBe "restroom"
        result.version shouldBe "test-1"
    }

    @Test
    fun `CNT-02 missing required field reports field path`(): Unit = rejected(pack({ it.remove("korean_text") }), "korean_text")

    @Test
    fun `CNT-03 duplicate ids are rejected`() {
        val files = pack()
        val cards = JSONObject().put("cards", JSONArray().put(content).put(content)).toString().toByteArray()
        files["cards.json"] = cards
        val manifest = JSONObject(String(files.getValue("manifest.json")))
        manifest
            .getJSONObject("files")
            .getJSONObject("cards.json")
            .put("size", cards.size)
            .put("sha256", digest(cards))
        files["manifest.json"] = manifest.toString().toByteArray()
        rejected(files, "id")
    }

    @Test
    fun `CNT-04 zero or overflowing focus dimensions are rejected`() {
        rejected(pack({ it.put("focus", JSONArray("[0.8,0,0.4,0.3]")) }), "focus")
        rejected(pack({ it.put("focus", JSONArray("[0,0,0,0.3]")) }), "focus")
    }

    @Test
    fun `CNT-05 missing image is rejected`(): Unit = rejected(pack().also { it.remove("images/restroom.webp") }, "images/restroom.webp")

    @Test
    fun `CNT-06 missing audio is rejected`(): Unit = rejected(pack().also { it.remove("audio/restroom.ogg") }, "audio/restroom.ogg")

    @Test
    fun `CNT-07 checksum and declared size must match`() {
        rejected(pack().also { it["audio/restroom.ogg"] = "OggSbad-fixture!".toByteArray() }, "audio/restroom.ogg")
    }

    @Test
    fun `CNT-08 unsupported schema version is rejected`(): Unit =
        rejected(pack(changeManifest = { it.put("schema_version", 99) }), "schema_version")

    @Test
    fun `CNT-09 newer app requirement is rejected`(): Unit =
        rejected(
            pack(changeManifest = {
                it.put("min_app_version", 2)
            }),
            "min_app_version",
        )

    @Test
    fun `CNT-10 unknown category is rejected`(): Unit = rejected(pack({ it.put("category", "UNKNOWN") }), "category")

    @Test
    fun `CNT-11 revision rollback is rejected`() {
        (runCatching { validate(pack(), mapOf("restroom" to 2)) }.exceptionOrNull() is PackValidationException) shouldBe true
    }

    @Test
    fun `CNT-12 malformed JSON is rejected`(): Unit = rejected(pack().also { it["manifest.json"] = "{".toByteArray() }, "manifest.json")

    @Test
    fun `CNT-13 traversal absolute windows and ambiguous paths are rejected`() {
        listOf("../outside", "/outside", "C:/outside", "images\\outside", "images/./outside", "images//outside").forEach { path ->
            rejected(
                pack(changeManifest = { it.getJSONObject("files").put(path, JSONObject().put("size", 0).put("sha256", "0".repeat(64))) }),
                "files",
            )
        }
    }

    @Test
    fun `CNT-14 oversized file and total size declarations are rejected before reading`() {
        rejected(pack(changeManifest = { it.getJSONObject("files").getJSONObject("cards.json").put("size", Long.MAX_VALUE) }), "size")
    }

    @Test
    fun `CNT-22 declared locale missing from a card fails build validation`(): Unit =
        rejected(pack(changeManifest = { it.put("locales", JSONArray().put("en").put("ja")) }), "l10n.ja")

    @Test
    fun `published text requires real review metadata`(): Unit =
        rejected(pack({ it.getJSONObject("l10n").getJSONObject("en").remove("reviewed_by") }), "reviewed_by")

    @Test
    fun `CNT-12 trailing JSON duplicate keys comments and invalid UTF8 are rejected`() {
        val valid = pack().getValue("manifest.json").toString(Charsets.UTF_8)
        listOf(
            (valid + " garbage").toByteArray(),
            valid.replace("\"schema_version\":1", "\"schema_version\":99,\"schema_version\":1").toByteArray(),
            valid.replaceFirst("{", "{/* comment */").toByteArray(),
            valid.replace("test-1", "test-'unquoted'").replace("\"test-'unquoted'\"", "'test-1'").toByteArray(),
        ).forEach { invalid -> rejected(pack().also { it["manifest.json"] = invalid }, "manifest.json") }
        rejected(pack().also { it["manifest.json"] = valid.toByteArray() + byteArrayOf(0xc3.toByte(), 0x28) }, "manifest.json")
    }

    @Test
    fun `publication status follows exact lowercase schema values`(): Unit =
        rejected(pack({ it.getJSONObject("l10n").getJSONObject("en").put("status", "PUBLISHED") }), "status")
}
