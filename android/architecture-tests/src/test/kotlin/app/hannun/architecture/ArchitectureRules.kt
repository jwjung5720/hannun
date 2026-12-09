package app.hannun.architecture

import com.lemonappdev.konsist.api.container.KoScope
import com.lemonappdev.konsist.api.declaration.KoFileDeclaration
import com.lemonappdev.konsist.api.declaration.KoInterfaceDeclaration

/**
 * Executable form of IMPLEMENTATION-DESIGN.md chapter 2 (lightweight hexagonal architecture).
 * Each rule returns violation messages so tests can prove the rule detects what it claims to.
 */
object ArchitectureRules {
    private const val DOMAIN_PREFIX = "app.hannun.core.domain"

    /** Matches `now(` calls whose argument is not a plain injected clock (`now(clock)`, `now(this.clock)`). */
    private const val NOT_A_CLOCK = """(?!\s*(?:this\.)?\w*[cC]lock\s*\))"""

    /** The domain may use Kotlin, coroutines and java.time only (IMPLEMENTATION-DESIGN.md 2.1). */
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
            "com.squareup.",
            "io.ktor.",
            "io.coil.",
            "coil.",
            "coil3.",
            "kotlinx.serialization.",
            "com.google.gson.",
            "org.json.",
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
            Regex("""\bLocalDate\.now\($NOT_A_CLOCK""") to "LocalDate.now(...) reads the system clock; use CurrentTime",
            Regex("""\bLocalDateTime\.now\($NOT_A_CLOCK""") to "LocalDateTime.now(...) reads the system clock; use CurrentTime",
            Regex("""\b(ZonedDateTime|OffsetDateTime|LocalTime|YearMonth|Year)\.now\($NOT_A_CLOCK""") to
                "java.time now(...) reads the system clock",
            Regex("""\bInstant\.now\($NOT_A_CLOCK""") to "Instant.now() reads the system clock",
            Regex("""\bClock\.system\w*\(""") to "Clock.system*() inside the domain; inject a Clock",
            Regex("""\bCalendar\.getInstance\(""") to "Calendar.getInstance() reads the system clock",
            Regex("""\bSystem\.currentTimeMillis\(""") to "System.currentTimeMillis()",
            Regex("""\bUUID\.randomUUID\(""") to "UUID.randomUUID() instead of IdGenerator",
            Regex("""\bDispatchers\.(IO|Default|Main|Unconfined)\b""") to "Dispatchers.* instead of AppDispatchers",
            Regex("""\bLocale\.getDefault\(""") to "Locale.getDefault() instead of the resolved app language",
            Regex("""\bThread\.sleep\(""") to "Thread.sleep()",
            Regex("""\bGlobalScope\b""") to "GlobalScope",
            Regex("""\.shuffled\(\s*\)|\.shuffle\(\s*\)""") to "unseeded shuffle; pass a seeded Random (ADR-14)",
            Regex("""\bRandom\.(Default|nextInt|nextLong|nextDouble|nextBoolean)\b""") to "ambient randomness; inject a seeded Random",
            Regex("""\bMath\.random\(""") to "Math.random()",
        )

    /** `:core:domain` must compile without Android or any DI/adapter framework (ADR-02). */
    fun domainMustBeFrameworkFree(scope: KoScope): List<String> =
        scope.files.flatMap { file ->
            val byImport =
                file.imports
                    .filter { import -> frameworkPrefixes.any { import.name.startsWith(it) } }
                    .map { "${file.path}: framework import ${it.name}" }
            val code = codeWithoutCommentsAndImports(file)
            val byQualifiedName =
                frameworkPrefixes
                    .filter { prefix -> Regex("""(?<![\w.])${Regex.escape(prefix)}\w""").containsMatchIn(code) }
                    .map { "${file.path}: fully qualified framework usage $it" }
            byImport + byQualifiedName
        }

    /** Time, ids, locale, threads and dispatchers must be injected (ADR-04, ADR-12). */
    fun noAmbientDependencies(scope: KoScope): List<String> =
        scope.files.flatMap { file ->
            val code = codeWithoutCommentsAndImports(file)
            ambientCalls
                .filter { (pattern, _) -> pattern.containsMatchIn(code) }
                .map { (_, description) -> "${file.path}: $description" }
        }

    /** Ports are the hexagon boundary: only interfaces (or a null object) may live in `..port` and below. */
    fun portsMustBeInterfaces(scope: KoScope): List<String> =
        scope.files
            .filter { inPackage(it, "port") }
            .flatMap { file ->
                file.classes().map { "${file.path}: class ${it.name} must be an interface in a port package" }
            }

    /** Dependencies point inward: the domain never imports adapters, features or UI (ADR-02). */
    fun domainMustNotDependOnOuterLayers(scope: KoScope): List<String> =
        scope.files.flatMap { file ->
            file.imports
                .filter { import -> outerLayerPrefixes.any { import.name.startsWith(it) } }
                .map { "${file.path}: outer-layer import ${it.name}" }
        }

    /** Use cases talk to ports and the model only, never to adapter libraries (any `..usecase..` package). */
    fun useCasesMustDependOnPortsOnly(scope: KoScope): List<String> {
        val allowed = listOf("kotlin.", "kotlinx.coroutines.", "java.time.", "java.util.", "$DOMAIN_PREFIX.")
        return scope.files
            .filter { inPackage(it, "usecase") }
            .flatMap { file ->
                file.imports
                    .filter { import -> allowed.none { import.name.startsWith(it) } }
                    .map { "${file.path}: use case imports ${it.name}" }
            }
    }

    fun portInterfaces(scope: KoScope): List<KoInterfaceDeclaration> =
        scope.files
            .filter { inPackage(it, "port") }
            .flatMap { it.interfaces() }

    /** Fakes exist to replace ports; a fake that implements nothing is a new, untested abstraction. */
    fun fakesMustImplementPorts(
        scope: KoScope,
        portNames: List<String>,
    ): List<String> =
        scope.files
            .flatMap { it.classes() }
            .filter { declaration -> fakePrefixes.any { declaration.name.startsWith(it) } }
            .filter { declaration ->
                val supertypes = declaration.parents().map { it.name }
                supertypes.none { it in portNames || it == "Clock" }
            }.map { "${it.path}: ${it.name} does not implement a domain port" }

    /**
     * User facing text must come from string resources so it can be localized (en/ja, IMPLEMENTATION-DESIGN.md 5.3).
     * Flags `Text("literal")`, `text = "literal"` and `contentDescription = "literal"`; empty strings are allowed.
     */
    fun noHardcodedUiText(scope: KoScope): List<String> {
        val patterns =
            listOf(
                Regex("""\bText\(\s*"[^"]"""),
                Regex("""\b(text|contentDescription|label|title|placeholder)\s*=\s*"[^"]"""),
            )
        return scope.files.flatMap { file ->
            val code = codeWithoutCommentsAndImports(file)
            patterns.flatMap { pattern ->
                pattern.findAll(code).map { "${file.path}: hard-coded UI text ${it.value.trim()}...; use stringResource" }.toList()
            }
        }
    }

    /**
     * JUnit 5 silently ignores `@Test` methods that return a value, e.g. `fun x() = runBlocking { ... }`.
     * An expression-bodied test must therefore declare `: Unit`; block bodies are always fine.
     */
    fun testsMustNotReturnValues(scope: KoScope): List<String> =
        scope
            .functions()
            .filter { it.hasAnnotationWithName("Test") }
            // runTest returns TestResult, which is Unit on the JVM, so those tests really do run.
            .filter { it.hasExpressionBody && it.returnType?.name != "Unit" && !it.text.contains("runTest") }
            .map { "${it.path}: @Test ${it.name} returns a value and would be silently skipped; declare : Unit" }

    private val fakePrefixes = listOf("Fake", "Sequential", "TestApp", "InMemory", "Recording")

    /** True for `...<segment>` and any sub package such as `...<segment>.out`. */
    private fun inPackage(
        file: KoFileDeclaration,
        segment: String,
    ): Boolean {
        val name = file.packagee?.name ?: return false
        return name.endsWith(".$segment") || name.contains(".$segment.")
    }

    private fun codeWithoutCommentsAndImports(file: KoFileDeclaration): String =
        file.text
            .replace(Regex("""/\*[\s\S]*?\*/"""), "")
            .replace(Regex("""(?m)^\s*//.*$"""), "")
            .replace(Regex("""(?m)^\s*(import|package)\s+.*$"""), "")
            .replace(Regex("""(?<![:"])//.*"""), "")
}
