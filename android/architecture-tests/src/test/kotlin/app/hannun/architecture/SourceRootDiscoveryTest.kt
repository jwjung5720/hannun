package app.hannun.architecture

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

class SourceRootDiscoveryTest {
    @TempDir lateinit var root: Path

    @Test
    fun `new modules and variant sources are discovered while build outputs and violation fixtures are excluded`() {
        listOf(
            "feature/future/src/main/kotlin",
            "app/src/debug/kotlin",
            "app/src/release/kotlin",
            "app/src/testDebug/kotlin",
            "architecture-tests/src/test/kotlin",
            "architecture-tests/src/test/fixtures",
            "app/build/generated/src/main/kotlin",
        ).forEach { Files.createDirectories(root.resolve(it)) }
        SourceRootDiscovery.production(root.toFile()).toSet() shouldBe
            setOf("feature/future/src/main/kotlin", "app/src/debug/kotlin", "app/src/release/kotlin")
        SourceRootDiscovery.tests(root.toFile()).toSet() shouldBe setOf("app/src/testDebug/kotlin", "architecture-tests/src/test/kotlin")
    }
}
