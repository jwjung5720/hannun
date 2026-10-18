package app.hannun.architecture

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.container.KoScope
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveAtLeastSize
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.io.File

class ArchitectureRulesTest {
    private val androidRoot = File(requireNotNull(System.getProperty("hannun.androidRoot")) { "hannun.androidRoot not set" })

    private fun scope(path: String): KoScope {
        val dir = File(androidRoot, path)
        require(dir.isDirectory) { "missing directory $dir" }
        // Konsist resolves directory paths relative to the Gradle project root (the android/ folder).
        return Konsist.scopeFromDirectory(path)
    }

    private fun fixture(name: String) = scope("architecture-tests/src/test/fixtures/$name")

    // ---- The rules detect violations (guards against rules that silently pass) ----

    @Test
    fun `framework imports are detected in the domain`() {
        ArchitectureRules.domainMustBeFrameworkFree(fixture("android-import")).shouldHaveAtLeastSize(3)
    }

    @Test
    fun `ambient time id locale thread and dispatcher access is detected`() {
        val violations = ArchitectureRules.noAmbientDependencies(fixture("ambient"))

        violations.size shouldBe 8
    }

    @Test
    fun `comments and clock injected calls are not violations`() {
        ArchitectureRules.noAmbientDependencies(fixture("clean")).shouldBeEmpty()
        ArchitectureRules.domainMustBeFrameworkFree(fixture("clean")).shouldBeEmpty()
    }

    @Test
    fun `a concrete class inside the port package is detected`() {
        ArchitectureRules.portsMustBeInterfaces(fixture("port-class")).shouldHaveAtLeastSize(1)
    }

    @Test
    fun `domain importing outer layers is detected`() {
        ArchitectureRules.domainMustNotDependOnOuterLayers(fixture("outer-layer")).shouldHaveAtLeastSize(2)
    }

    @Test
    fun `use cases importing an adapter library are detected`() {
        ArchitectureRules.useCasesMustDependOnPortsOnly(fixture("usecase")).shouldHaveAtLeastSize(1)
    }

    @Test
    fun `ports in sub packages such as port out are checked`() {
        ArchitectureRules.portsMustBeInterfaces(fixture("subpackage-port")).shouldHaveAtLeastSize(1)
    }

    @Test
    fun `use cases in sub packages are checked`() {
        ArchitectureRules.useCasesMustDependOnPortsOnly(fixture("subpackage-usecase")).shouldHaveAtLeastSize(1)
    }

    @Test
    fun `fully qualified framework usage without an import is detected`() {
        ArchitectureRules.domainMustBeFrameworkFree(fixture("fqn")).shouldHaveAtLeastSize(2)
    }

    @Test
    fun `system clock zone based now unseeded randomness and calendars are detected`() {
        ArchitectureRules.noAmbientDependencies(fixture("ambient2")).size shouldBe 7
    }

    @Test
    fun `seeded shuffling and clock injected dates are allowed`() {
        ArchitectureRules.noAmbientDependencies(fixture("clean")).shouldBeEmpty()
    }

    @Test
    fun `literal user facing text in compose calls is detected`() {
        ArchitectureRules.noHardcodedUiText(fixture("hardcoded-text")).shouldHaveAtLeastSize(3)
    }

    @Test
    fun `string resources empty text null descriptions and non literal values are allowed`() {
        ArchitectureRules.noHardcodedUiText(fixture("localized-text")).shouldBeEmpty()
    }

    @Test
    fun `value returning test functions that junit would silently skip are detected`() {
        ArchitectureRules.testsMustNotReturnValues(fixture("silent-test")).size shouldBe 1
    }

    // ---- The production code obeys the rules ----

    private val domain get() = scope("core/domain/src/main")
    private val testingFakes get() = scope("core/testing/src/main")

    @Test
    fun `the domain scope is not empty so the rules are not vacuous`() {
        domain.files.shouldNotBeEmpty()
        ArchitectureRules.portInterfaces(domain).map { it.name }.shouldHaveAtLeastSize(3)
    }

    @Test
    fun `domain is free of android and dependency injection framework imports`() {
        ArchitectureRules.domainMustBeFrameworkFree(domain).shouldBeEmpty()
    }

    @Test
    fun `domain has no ambient time id locale thread or dispatcher access`() {
        ArchitectureRules.noAmbientDependencies(domain).shouldBeEmpty()
    }

    @Test
    fun `the port package contains only interfaces`() {
        ArchitectureRules.portsMustBeInterfaces(domain).shouldBeEmpty()
    }

    @Test
    fun `domain does not depend on outer layers`() {
        ArchitectureRules.domainMustNotDependOnOuterLayers(domain).shouldBeEmpty()
    }

    @Test
    fun `use cases depend on ports and models only`() {
        ArchitectureRules.useCasesMustDependOnPortsOnly(domain).shouldBeEmpty()
    }

    @Test
    fun `test fakes implement a domain port so they cannot drift into new abstractions`() {
        ArchitectureRules
            .fakesMustImplementPorts(testingFakes, ArchitectureRules.portInterfaces(domain).map { it.name })
            .shouldBeEmpty()
    }

    @Test
    fun `no test in the repository would be silently skipped by junit`() {
        val violations =
            listOf(
                "core/domain/src/test",
                "core/testing/src",
                "core/data/src/test",
                "core/audio/src/test",
                "core/designsystem/src/test",
                "feature/onboarding/src/test",
                "feature[redacted]test",
                "feature/learn/src/test",
                "app/src/test",
                "architecture-tests/src/test/kotlin",
            ).flatMap { ArchitectureRules.testsMustNotReturnValues(scope(it)) }

        violations.shouldBeEmpty()
    }

    @Test
    fun `app shell has no hardcoded user facing text`() {
        ArchitectureRules.noHardcodedUiText(scope("app/src/main")).shouldBeEmpty()
        ArchitectureRules.noHardcodedUiText(scope("core/designsystem/src/main")).shouldBeEmpty()
        ArchitectureRules.noHardcodedUiText(scope("feature/onboarding/src/main")).shouldBeEmpty()
        ArchitectureRules.noHardcodedUiText(scope("feature[redacted]main")).shouldBeEmpty()
        ArchitectureRules.noHardcodedUiText(scope("feature/learn/src/main")).shouldBeEmpty()
    }

    @Test
    fun `the domain module build does not apply an android plugin`() {
        val build = File(androidRoot, "core/domain/build.gradle.kts").readText()

        Regex("""com\.android|android\s*\{""").containsMatchIn(build) shouldBe false
    }

    @Test
    fun `data never enables destructive migration fallback`() {
        val sources = File(androidRoot, "core/data/src/main").walkTopDown().filter { it.extension == "kt" }.toList()
        sources.shouldNotBeEmpty()
        sources.any { it.readText().contains("fallbackToDestructiveMigration") } shouldBe false
    }
}
