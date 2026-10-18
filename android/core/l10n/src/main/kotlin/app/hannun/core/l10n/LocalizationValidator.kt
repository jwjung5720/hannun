package app.hannun.core.l10n

import org.w3c.dom.Element
import org.xml.sax.InputSource
import org.xml.sax.SAXParseException
import org.xml.sax.helpers.DefaultHandler
import java.io.StringReader
import java.util.IllegalFormatException
import java.util.Locale
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

data class LocalizationIssue(
    val rule: String,
    val key: String,
    val detail: String,
)

/** Source-resource checks. Policy is injected from the repository glossary and explicit exceptions. */
class LocalizationValidator(
    private val identicalAllowlist: Set<String> = emptySet(),
    private val terms: Map<String, Map<String, String>> = emptyMap(),
    private val forbiddenJapanese: List<Regex> = emptyList(),
    private val englishBudgets: Map<String, Int> = emptyMap(),
    private val japaneseBudgets: Map<String, Int> = emptyMap(),
) {
    private data class Entry(
        val kind: String,
        val values: Map<String, String>,
        val translated: Boolean,
        val formatted: Boolean,
    )

    private val argument = Regex("""%(?:(\d+)[$])?[-#+ 0,(<]*\d*(?:\.\d+)?([tT]?[a-zA-Z%])""")

    fun warnings(
        english: List<String>,
        japanese: List<String>,
    ): List<LocalizationIssue> {
        val parsing = mutableListOf<LocalizationIssue>()
        val en = parseAll(english, "en", parsing) ?: return emptyList()
        val ja = parseAll(japanese, "ja", parsing) ?: return emptyList()
        val warnings = mutableListOf<LocalizationIssue>()

        fun length(value: String): Int {
            val visible = argument.replace(value) { if (it.groupValues[2] == "d") "10" else "…" }.replace("\\n", "\n")
            return visible.codePointCount(0, visible.length)
        }
        en.filterValues { it.translated }.forEach { (key, source) ->
            val target = ja[key] ?: return@forEach
            val originalLength = source.values.values.maxOfOrNull(::length) ?: 0
            val localizedLength = target.values.values.maxOfOrNull(::length) ?: 0
            englishBudgets[key]?.let {
                if (originalLength >
                    it
                ) {
                    warnings += LocalizationIssue("LENGTH", key, "English $originalLength exceeds preferred $it characters")
                }
            }
            japaneseBudgets[key]?.let {
                if (localizedLength >
                    it
                ) {
                    warnings += LocalizationIssue("LENGTH", key, "Japanese $localizedLength exceeds preferred $it characters")
                }
            }
            if (originalLength > 0 &&
                localizedLength > originalLength * 1.6
            ) {
                warnings +=
                    LocalizationIssue("LENGTH_RATIO", key, "Japanese is over 1.6 times the English character count")
            }
        }
        return warnings
    }

    fun validate(
        english: String,
        japanese: String,
    ): List<LocalizationIssue> = validate(listOf(english), listOf(japanese))

    fun validate(
        english: List<String>,
        japanese: List<String>,
    ): List<LocalizationIssue> {
        val issues = mutableListOf<LocalizationIssue>()
        val en = parseAll(english, "en", issues) ?: return issues
        val ja = parseAll(japanese, "ja", issues) ?: return issues
        val source = en.filterValues { it.translated }
        val target = ja.filterKeys { en[it]?.translated != false }
        (source.keys - target.keys).forEach { issues += LocalizationIssue("L10N-06", it, "Missing Japanese key") }
        (target.keys - source.keys).forEach { issues += LocalizationIssue("L10N-06", it, "Missing English key") }
        source.forEach { (key, original) ->
            val translated = target[key] ?: return@forEach
            if (original.kind != translated.kind) {
                issues += LocalizationIssue("L10N-06", key, "Resource kinds differ")
                return@forEach
            }
            if (original.kind == "plurals") {
                if (!original.values.keys.containsAll(setOf("one", "other"))) {
                    issues +=
                        LocalizationIssue("L10N-08", key, "English requires one and other")
                }
                if (translated.values.keys != setOf("other")) issues += LocalizationIssue("L10N-08", key, "Japanese requires only other")
            }
            val reference =
                original.values["other"] ?: original.values.values
                    .firstOrNull()
                    .orEmpty()
            val signature = if (original.formatted) signature(reference, key, issues) else emptyList()
            if (original.formatted != translated.formatted) issues += LocalizationIssue("L10N-07", key, "Formatting flags differ")
            listOf(original, translated).forEach { entry ->
                entry.values.values.forEach { value ->
                    if (entry.formatted &&
                        signature(value, key, issues) != signature
                    ) {
                        issues +=
                            LocalizationIssue("L10N-07", key, "Argument types or occurrence counts differ")
                    }
                }
            }
            translated.values.forEach { (quantity, value) ->
                val sourceValue = original.values[quantity] ?: reference
                if (sourceValue == value &&
                    key !in identicalAllowlist
                ) {
                    issues += LocalizationIssue("L10N-09", key, "Japanese copy is identical to English")
                }
                forbiddenJapanese.filter { it.containsMatchIn(value) }.forEach {
                    issues += LocalizationIssue("L10N-11", key, "Forbidden Japanese pattern: ${it.pattern}")
                }
            }
            terms[key]?.forEach { (locale, expected) ->
                val entry = if (locale == "en") original else translated
                if (entry.values.values.any { it.trim() != expected }) {
                    issues +=
                        LocalizationIssue("L10N-10", key, "Fixed $locale term must be $expected")
                }
            }
        }
        return issues.distinct()
    }

    private fun signature(
        value: String,
        key: String,
        issues: MutableList<LocalizationIssue>,
    ): List<String> {
        val matches = argument.findAll(value).toList()
        if (value.indices.any { value[it] == '%' && matches.none { match -> it in match.range } }) {
            issues +=
                LocalizationIssue("L10N-07", key, "Incomplete format or unescaped percent; use %% or formatted=false for literal copy")
        }
        return matches
            .mapNotNull { match ->
                val type = match.groupValues[2]
                if (!validFormat(match.value, type)) {
                    issues +=
                        LocalizationIssue("L10N-07", key, "Invalid or unbounded format: ${match.value}")
                }
                if (type == "%" || type == "n") return@mapNotNull null
                val index = match.groupValues[1]
                if (index.isEmpty()) issues += LocalizationIssue("L10N-07", key, "Use explicit numbered arguments")
                "$index:$type"
            }.sorted()
    }

    private fun validFormat(
        token: String,
        type: String,
    ): Boolean {
        val prefix = Regex("""^%\d+[$]""")
        val withoutIndex = prefix.replace(token, "%")
        // Probe only bounded formats; a malicious or mistaken width must not allocate huge buffers.
        if (Regex("\\d+").findAll(withoutIndex).any { (it.value.toIntOrNull() ?: Int.MAX_VALUE) > 1_000 }) return false
        val index = Regex("""^%(\d+)[$]""").find(token)?.groupValues?.get(1)
        if (index != null && (index.toIntOrNull() ?: 0) < 1) return false
        val normalized = prefix.replace(token) { "%1${'$'}" }
        val sample: Any =
            when {
                type.startsWith("t", ignoreCase = true) -> 0L
                type.lowercase() in setOf("d", "o", "x") -> 0L
                type.lowercase() in setOf("e", "f", "g", "a") -> 0.0
                type.equals("c", ignoreCase = true) -> 'a'
                type.equals("b", ignoreCase = true) -> false
                else -> ""
            }
        return try {
            String.format(Locale.ROOT, normalized, sample)
            true
        } catch (_: IllegalFormatException) {
            false
        }
    }

    private fun parseAll(
        files: List<String>,
        locale: String,
        issues: MutableList<LocalizationIssue>,
    ): Map<String, Entry>? {
        val entries = linkedMapOf<String, Entry>()
        files.forEach { xml ->
            val parsed = parse(xml, locale, issues) ?: return null
            parsed.forEach { (key, entry) ->
                if (key in entries) issues += LocalizationIssue("L10N-06", key, "Duplicate $locale key across files")
                entries[key] = entry
            }
        }
        return entries
    }

    private fun parse(
        xml: String,
        locale: String,
        issues: MutableList<LocalizationIssue>,
    ): Map<String, Entry>? {
        return try {
            val factory =
                DocumentBuilderFactory.newInstance().apply {
                    setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
                    setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
                    setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "")
                    setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "")
                    isXIncludeAware = false
                    isExpandEntityReferences = false
                }
            val builder =
                factory.newDocumentBuilder().apply {
                    setErrorHandler(
                        object : DefaultHandler() {
                            override fun fatalError(exception: SAXParseException): Unit = throw exception

                            override fun error(exception: SAXParseException): Unit = throw exception
                        },
                    )
                }
            val root = builder.parse(InputSource(StringReader(xml))).documentElement
            require(root.tagName == "resources")
            val entries = linkedMapOf<String, Entry>()
            repeat(root.childNodes.length) { index ->
                val node = root.childNodes.item(index) as? Element ?: return@repeat
                if (node.tagName !in setOf("string", "plurals")) return@repeat
                val key = node.getAttribute("name")
                require(key.isNotEmpty())
                if (key in entries) issues += LocalizationIssue("L10N-06", key, "Duplicate $locale key")
                val values = linkedMapOf<String, String>()
                if (node.tagName == "string") {
                    values["text"] = node.textContent
                } else {
                    repeat(node.childNodes.length) { itemIndex ->
                        val item = node.childNodes.item(itemIndex) as? Element ?: return@repeat
                        require(item.tagName == "item")
                        val quantity = item.getAttribute("quantity")
                        if (quantity in values) issues += LocalizationIssue("L10N-08", key, "Duplicate $locale plural category")
                        values[quantity] = item.textContent
                    }
                }
                entries[key] =
                    Entry(node.tagName, values, node.getAttribute("translatable") != "false", node.getAttribute("formatted") != "false")
            }
            entries
        } catch (_: Exception) {
            issues += LocalizationIssue("XML", locale, "Malformed or unsafe resource XML")
            null
        }
    }
}
