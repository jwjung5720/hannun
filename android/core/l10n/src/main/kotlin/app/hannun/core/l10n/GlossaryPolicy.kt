package app.hannun.core.l10n

data class GlossaryPolicy(
    val terms: Map<String, Map<String, String>>,
    val forbiddenJapanese: List<Regex>,
) {
    companion object {
        /** Strict repository-owned YAML schema: concept maps with plain scalar fields only. */
        fun parse(yaml: String): GlossaryPolicy {
            val concepts = linkedMapOf<String, MutableMap<String, String>>()
            var current: MutableMap<String, String>? = null
            yaml.lineSequence().forEach { raw ->
                val line = raw.substringBefore('#').trimEnd()
                if (line.isBlank()) return@forEach
                val concept = Regex("^([a-z][a-z_0-9]*):$").matchEntire(line)
                if (concept != null) {
                    val name = concept.groupValues[1]
                    require(name !in concepts) { "Duplicate glossary concept: $name" }
                    current = linkedMapOf<String, String>().also { concepts[name] = it }
                } else {
                    val field =
                        requireNotNull(
                            Regex("^  (en|ja|keys|forbidden_ja): (.+)$").matchEntire(line),
                        ) { "Unsupported glossary field: $line" }
                    val fields = requireNotNull(current) { "Glossary field needs a concept" }
                    val key = field.groupValues[1]
                    require(key !in fields) { "Duplicate glossary field: $key" }
                    fields[key] =
                        field.groupValues[2]
                            .trim()
                            .removeSurrounding("\"")
                            .removeSurrounding("'")
                }
            }
            require(concepts.isNotEmpty()) { "Empty glossary" }
            val terms = linkedMapOf<String, Map<String, String>>()
            val forbidden = mutableListOf<Regex>()
            concepts.forEach { (name, fields) ->
                require(!fields["en"].isNullOrBlank() && !fields["ja"].isNullOrBlank()) { "$name requires en and ja" }
                fields["keys"]?.split(',')?.map(String::trim)?.forEach { key ->
                    require(key.matches(Regex("[a-z][a-z_0-9]*")) && key !in terms) { "Invalid or duplicate glossary resource key: $key" }
                    terms[key] = mapOf("en" to fields.getValue("en"), "ja" to fields.getValue("ja"))
                }
                fields["forbidden_ja"]?.let { forbidden += Regex(it) }
            }
            return GlossaryPolicy(terms, forbidden)
        }
    }
}
