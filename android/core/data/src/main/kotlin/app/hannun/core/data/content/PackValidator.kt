package app.hannun.core.data.content

import android.graphics.BitmapFactory
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.CardTranslation
import app.hannun.core.domain.model.Category
import app.hannun.core.domain.model.ContentCard
import app.hannun.core.domain.model.ContentPack
import app.hannun.core.domain.model.FocusRegion
import app.hannun.core.domain.model.PublicationStatus
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.time.LocalDate
import kotlin.math.abs

class PackValidationException(
    val field: String,
    detail: String,
) : IllegalArgumentException("$field: $detail")

/** The same validator runs for bundled content, CI and runtime installation. */
class PackValidator(
    private val appVersion: Int,
    private val strictLocales: Boolean = true,
) {
    private fun invalid(
        path: String,
        detail: String,
    ): Nothing = throw PackValidationException(path, detail)

    private fun check(
        condition: Boolean,
        path: String,
        detail: String = "invalid value",
    ) {
        if (!condition) invalid(path, detail)
    }

    private fun JSONObject.text(
        key: String,
        path: String,
        max: Int = Int.MAX_VALUE,
    ): String {
        val value = opt(key)
        check(value is String && value.isNotBlank() && value.length <= max, "$path.$key", "required string (max $max)")
        return value as String
    }

    private fun JSONObject.integer(
        key: String,
        path: String,
    ): Long {
        val value = opt(key)
        check(value is Int || value is Long, "$path.$key", "required integer")
        return (value as Number).toLong()
    }

    private fun JSONObject.obj(
        key: String,
        path: String,
    ): JSONObject = optJSONObject(key) ?: invalid("$path.$key", "required object")

    private fun JSONObject.array(
        key: String,
        path: String,
    ): JSONArray = optJSONArray(key) ?: invalid("$path.$key", "required array")

    private fun read(
        source: PackSource,
        path: String,
        limit: Long,
    ): ByteArray =
        try {
            source.read(path, limit)
        } catch (failure: Exception) {
            invalid(path, failure.message ?: "read failed")
        }

    private fun json(
        bytes: ByteArray,
        path: String,
    ): JSONObject = strictPackJson(bytes, path)

    fun validate(
        source: PackSource,
        previousRevisions: Map<String, Int> = emptyMap(),
    ): ContentPack {
        val manifest = json(read(source, "manifest.json", MAX_MANIFEST), "manifest.json")
        check(manifest.integer("schema_version", "manifest") == 1L, "manifest.schema_version", "unsupported schema")
        val minimum = manifest.integer("min_app_version", "manifest")
        check(minimum in 1..appVersion.toLong(), "manifest.min_app_version", "app update required")
        val version = manifest.text("pack_version", "manifest", 80)
        check(version.matches(Regex("[a-zA-Z0-9._-]{1,80}")), "manifest.pack_version")
        val localesJson = manifest.array("locales", "manifest")
        val locales =
            (0 until localesJson.length()).map {
                val tag = localesJson.opt(it)
                check(tag is String && tag.matches(Regex("[a-z]{2,3}(-[A-Za-z0-9]{2,8})*")), "manifest.locales")
                tag as String
            }
        check("en" in locales && locales.distinct().size == locales.size, "manifest.locales")
        val entries = manifest.obj("files", "manifest")
        val paths = entries.keys().asSequence().toList()
        check(paths.isNotEmpty() && paths.size <= MAX_ENTRIES, "manifest.files")
        var total = 0L
        // Check all declared sizes and names before reading any payload.
        paths.forEach { path ->
            check(safePackPath(path) && path != "manifest.json", "manifest.files.$path", "unsafe path")
            val entry = entries.obj(path, "manifest.files")
            val size = entry.integer("size", "manifest.files.$path")
            check(size in 1..MAX_FILE, "manifest.files.$path.size", "file size limit")
            total += size
            check(total <= MAX_TOTAL, "manifest.files.size", "total size limit")
        }
        val files =
            paths.associateWith { path ->
                val entry = entries.getJSONObject(path)
                val bytes = read(source, path, entry.getLong("size"))
                check(bytes.size.toLong() == entry.getLong("size"), "manifest.files.$path.size", "size mismatch")
                val expected = entry.text("sha256", "manifest.files.$path", 64)
                val actual = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
                check(expected.matches(Regex("[0-9a-f]{64}")) && expected == actual, "manifest.files.$path.sha256", "checksum mismatch")
                bytes
            }
        val cardsJson =
            json(
                files["cards.json"] ?: invalid("manifest.files.cards.json", "missing"),
                "cards.json",
            ).array("cards", "cards.json")
        check(cardsJson.length() in 1..MAX_CARDS, "cards.json.cards", "card count limit")
        val cards =
            (0 until cardsJson.length()).map { index ->
                val path = "cards[$index]"
                val row = cardsJson.optJSONObject(index) ?: invalid(path, "required object")
                card(row, path, files, locales, previousRevisions)
            }
        check(cards.map { it.id }.distinct().size == cards.size, "cards.id", "duplicate IDs")
        val withdrawn = manifest.array("withdrawn", "manifest")
        val removed =
            (0 until withdrawn.length()).map {
                val id = withdrawn.opt(it)
                check(id is String && id.matches(ID_PATTERN), "manifest.withdrawn")
                CardId(id as String)
            }
        check(removed.distinct().size == removed.size, "manifest.withdrawn", "duplicate IDs")
        return ContentPack(version, cards, removed.toSet())
    }

    private fun card(
        row: JSONObject,
        path: String,
        files: Map<String, ByteArray>,
        locales: List<String>,
        previous: Map<String, Int>,
    ): ContentCard {
        val id = row.text("id", path, 40)
        check(id.matches(ID_PATTERN), "$path.id")
        val revision = row.integer("revision", path)
        check(revision in 1..Int.MAX_VALUE.toLong() && revision >= (previous[id] ?: 0), "$path.revision", "revision rollback")
        val category =
            try {
                Category.valueOf(row.text("category", path))
            } catch (
                _: IllegalArgumentException,
            ) {
                invalid("$path.category", "unknown category")
            }
        val korean = row.text("korean_text", path, 20)
        val image = row.text("image", path)
        val audio = row.text("audio", path)
        check(safePackPath(image) && image.endsWith(".webp") && image in files, "$path.image", "missing image")
        check(safePackPath(audio) && audio.endsWith(".ogg") && audio in files, "$path.audio", "missing audio")
        val imageBytes = files.getValue(image)
        check(
            imageBytes.size >= 12 &&
                imageBytes.copyOfRange(0, 4).contentEquals("RIFF".toByteArray()) &&
                imageBytes.copyOfRange(8, 12).contentEquals("WEBP".toByteArray()),
            "$path.image",
            "expected WebP",
        )
        val options = BitmapFactory.Options().also { it.inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size, options)
        check(
            options.outWidth > 0 &&
                options.outHeight > 0 &&
                abs(options.outWidth.toDouble() / options.outHeight - 4.0 / 3.0) <= 0.02 &&
                maxOf(options.outWidth, options.outHeight) <= 1440,
            "$path.image",
            "expected 4:3 image, max 1440px",
        )
        check(
            files
                .getValue(audio)
                .take(4)
                .toByteArray()
                .contentEquals("OggS".toByteArray()),
            "$path.audio",
            "expected Ogg",
        )
        val focusJson = row.array("focus", path)
        check(focusJson.length() == 4, "$path.focus")
        val focus =
            try {
                val values = (0..3).map { (focusJson.opt(it) as? Number)?.toDouble() ?: invalid("$path.focus", "expected number") }
                FocusRegion(values[0], values[1], values[2], values[3])
            } catch (_: IllegalArgumentException) {
                invalid("$path.focus", "outside image bounds")
            }
        val l10n = row.obj("l10n", path)
        check(l10n.length() > 0, "$path.l10n")
        val translations =
            l10n.keys().asSequence().associateWith { locale ->
                translation(l10n.obj(locale, "$path.l10n"), "$path.l10n.$locale")
            }
        val hasPublished = translations.values.any { it.status == PublicationStatus.PUBLISHED }
        if (hasPublished) {
            check(translations["en"]?.status == PublicationStatus.PUBLISHED, "$path.l10n.en", "published English fallback required")
            if (strictLocales) {
                locales.forEach { locale ->
                    check(translations[locale]?.status == PublicationStatus.PUBLISHED, "$path.l10n.$locale", "published locale required")
                }
            }
        } else {
            // Unreviewed development source may be packaged, but repositories never expose it.
            locales.forEach { check(it in translations, "$path.l10n.$it", "missing locale") }
        }
        return ContentCard(CardId(id), revision.toInt(), category, korean, image, audio, focus, translations)
    }

    private fun translation(
        row: JSONObject,
        path: String,
    ): CardTranslation {
        val status =
            when (row.text("status", path)) {
                "draft" -> PublicationStatus.DRAFT
                "reviewed" -> PublicationStatus.REVIEWED
                "published" -> PublicationStatus.PUBLISHED
                else -> invalid("$path.status", "unknown publication status")
            }
        if (status != PublicationStatus.DRAFT) {
            row.text("reviewed_by", path, 100)
            val date = row.text("reviewed_at", path)
            try {
                LocalDate.parse(date)
            } catch (_: java.time.DateTimeException) {
                invalid("$path.reviewed_at", "expected ISO date")
            }
        }
        val phrase = row.obj("phrase", path)

        fun optional(
            key: String,
            max: Int,
        ): String? = if (!row.has(key) || row.isNull(key)) null else row.text(key, path, max)
        return CardTranslation(
            row.text("meaning", path, 40),
            row.text("context", path, 160),
            phrase.text("ko", "$path.phrase", 160),
            phrase.text("text", "$path.phrase", 160),
            row.text("alt", path, 160),
            optional("note", 120),
            optional("reading", 40),
            status,
        )
    }

    companion object {
        const val MAX_MANIFEST = 1024L * 1024
        const val MAX_FILE = 16L * 1024 * 1024
        const val MAX_TOTAL = 64L * 1024 * 1024
        const val MAX_ENTRIES = 10000
        const val MAX_CARDS = 5000
        private val ID_PATTERN = Regex("[a-z0-9_]{2,40}")
    }
}
