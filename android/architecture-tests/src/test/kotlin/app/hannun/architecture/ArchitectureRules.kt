package app.hannun.architecture

import com.lemonappdev.konsist.api.container.KoScope
import com.lemonappdev.konsist.api.declaration.KoInterfaceDeclaration

/**
 * Executable form of IMPLEMENTATION-DESIGN.md chapter 2 (lightweight hexagonal architecture).
 * Each rule returns violation messages so tests can prove the rule detects what it claims to.
 */
object ArchitectureRules {
    private const val DOMAIN_PREFIX = "app.hannun.core.domain"

    private val frameworkPrefixes =
        listOf(
            "android.",
            "androidx.",
            "com.google.android.",
            "dagger.",
            "javax.inject.",
            "jakarta.inject.",
            "okhttp3.",
            "retrofit2.",
            "coil.",
            "io.coil.",
        )

    private val outerLayerPrefixes =
        listOf(
            "app.hannun.core.data",
            "app.hannun.core.designsystem",
            "app.hannun.core.audio",
            "app.hannun.core.l10n",
            "app.hannun.feature",
            "app.hannun.app",
        )

    private val ambientCalls =
        listOf(
            Regex("""\bLocalDate\.now\(\s*\)""") to "LocalDate.now() without a Clock",
            Regex("""\bLocalDateTime\.now\(\s*\)""") to "LocalDateTime.now() without a Clock",
            Regex("""\bInstant\.now\(\s*\)""") to "Instant.now() without a Clock",
            Regex("""\bSystem\.currentTimeMillis\(""") to "System.currentTimeMillis()",
            Regex("""\bUUID\.randomUUID\(""") to "UUID.randomUUID() instead of IdGenerator",
            Regex("""\bDispatchers\.(IO|Default|Main|Unconfined)\b""") to "Dispatchers.* instead of AppDispatchers",
            Regex("""\bLocale\.getDefault\(""") to "Locale.getDefault() instead of the resolved app language",
            Regex("""\bThread\.sleep\(""") to "Thread.sleep()",
            Regex("""\bGlobalScope\b""") to "GlobalScope",
        )

    /** `:core:domain` must compile without Android or any DI/adapter framework (ADR-02). */
    fun domainMustBeFrameworkFree(scope: KoScope): List<String> =
        scope.files.flatMap { file ->
            file.imports
                .filter { import -> frameworkPrefixes.any { import.name.startsWith(it) } }
                .map { "${file.path}: framework import ${it.name}" }
        }

    /** Time, ids, locale, threads and dispatchers must be injected (ADR-04, ADR-12). */
    fun noAmbientDependencies(scope: KoScope): List<String> =
        scope.files.flatMap { file ->
            val code = stripComments(file.text)
            ambientCalls
                .filter { (pattern, _) -> pattern.containsMatchIn(code) }
                .map { (_, description) -> "${file.path}: $description" }
        }

    /** Ports are the hexagon boundary: only interfaces (or a null object) may live in `..port`. */
    fun portsMustBeInterfaces(scope: KoScope): List<String> =
        scope.files
            .filter { it.packagee?.name?.endsWith(".port") == true }
            .flatMap { file -> file.classes().map { "${file.path}: class ${it.name} must be an interface in a port package" } }

    /** Dependencies point inward: the domain never imports adapters, features or UI (ADR-02). */
    fun domainMustNotDependOnOuterLayers(scope: KoScope): List<String> =
        scope.files.flatMap { file ->
            file.imports
                .filter { import -> outerLayerPrefixes.any { import.name.startsWith(it) } }
                .map { "${file.path}: outer-layer import ${it.name}" }
        }

    /** Use cases talk to ports and the model only, never to adapter libraries. */
    fun useCasesMustDependOnPortsOnly(scope: KoScope): List<String> {
        val allowed = listOf("kotlin.", "kotlinx.coroutines.", "java.time.", "java.util.", DOMAIN_PREFIX)
        return scope.files
            .filter { it.packagee?.name?.endsWith(".usecase") == true }
            .flatMap { file ->
                file.imports
                    .filter { import -> allowed.none { import.name.startsWith(it) } }
                    .map { "${file.path}: use case imports ${it.name}" }
            }
    }

    fun portInterfaces(scope: KoScope): List<KoInterfaceDeclaration> =
        scope.files
            .filter { it.packagee?.name?.endsWith(".port") == true }
            .flatMap { it.interfaces() }

    /** Fakes exist to replace ports; a fake that implements nothing is a new, untested abstraction. */
    fun fakesMustImplementPorts(
        scope: KoScope,
        portNames: List<String>,
    ): List<String> =
        scope.files
            .flatMap { it.classes() }
            .filter { it.name.startsWith("Fake") || it.name.startsWith("Sequential") || it.name.startsWith("TestApp") }
            .filter { declaration ->
                val supertypes = declaration.parents().map { it.name }
                supertypes.none { it in portNames || it == "Clock" }
            }.map { "${it.path}: ${it.name} does not implement a domain port" }

    private fun stripComments(source: String): String =
        source
            .replace(Regex("""/\*[\s\S]*?\*/"""), "")
            .replace(Regex("""//.*"""), "")
}
