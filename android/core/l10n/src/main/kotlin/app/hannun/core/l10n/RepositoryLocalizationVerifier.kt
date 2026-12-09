package app.hannun.core.l10n

import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes
import java.util.Properties

class RepositoryLocalizationVerifier(
    private val androidRoot: Path,
    private val policyRoot: Path,
) {
    var warnings: List<String> = emptyList()
        private set

    fun verify(): List<String> {
        val glossary = GlossaryPolicy.parse(Files.readString(policyRoot.resolve("glossary.yaml")))

        fun policyLines(name: String): List<String> =
            Files
                .readAllLines(policyRoot.resolve(name))
                .map {
                    it.substringBefore('#').trim()
                }.filter { it.isNotEmpty() }
        val budgets = Properties().apply { Files.newBufferedReader(policyRoot.resolve("length-budgets.properties")).use(::load) }

        fun limits(locale: String) =
            budgets.stringPropertyNames().filter { it.endsWith(".$locale") }.associate { key ->
                key.removeSuffix(".$locale") to budgets.getProperty(key).toInt().also { require(it > 0) }
            }
        val validator =
            LocalizationValidator(
                policyLines("identical-allowlist.txt").toSet(),
                glossary.terms,
                glossary.forbiddenJapanese + policyLines("forbidden-ja.txt").map(::Regex),
                limits("en"),
                limits("ja"),
            )
        val catalogs = linkedSetOf<Path>()
        Files.walkFileTree(
            androidRoot,
            object : SimpleFileVisitor<Path>() {
                override fun preVisitDirectory(
                    dir: Path,
                    attrs: BasicFileAttributes,
                ): FileVisitResult {
                    if (dir.fileName.toString() in setOf("build", ".gradle", ".tmp", ".git")) return FileVisitResult.SKIP_SUBTREE
                    if (dir.parent?.fileName?.toString() == "src" &&
                        (dir.fileName.toString().startsWith("test") || dir.fileName.toString().startsWith("androidTest"))
                    ) {
                        return FileVisitResult.SKIP_SUBTREE
                    }
                    if (dir.fileName.toString() in setOf("values", "values-ja") &&
                        dir.parent.fileName.toString() == "res" &&
                        dir.any { it.toString() == "src" }
                    ) {
                        catalogs.add(dir.parent)
                    }
                    return FileVisitResult.CONTINUE
                }
            },
        )
        check(catalogs.isNotEmpty()) { "No source resource catalogs found" }

        fun files(folder: Path): List<String> =
            if (!Files.isDirectory(folder)) {
                emptyList()
            } else {
                Files.list(folder).use { paths ->
                    paths
                        .filter { it.fileName.toString().endsWith(".xml") }
                        .sorted()
                        .map(Files::readString)
                        .toList()
                }
            }
        val notices = mutableListOf<String>()
        val errors =
            catalogs.sorted().flatMap { catalog ->
                val english = files(catalog.resolve("values"))
                val japanese = files(catalog.resolve("values-ja"))
                notices +=
                    validator.warnings(english, japanese).map { "${androidRoot.relativize(catalog)}: ${it.rule} ${it.key}: ${it.detail}" }
                validator.validate(english, japanese).map { issue ->
                    "${androidRoot.relativize(catalog)}: ${issue.rule} ${issue.key}: ${issue.detail}"
                }
            }
        warnings = notices
        return errors
    }
}
