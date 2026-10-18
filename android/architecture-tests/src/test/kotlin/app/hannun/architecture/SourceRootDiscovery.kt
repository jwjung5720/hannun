package app.hannun.architecture

import java.io.File

object SourceRootDiscovery {
    private fun roots(
        root: File,
        accepts: (String) -> Boolean,
    ): List<String> =
        root
            .walkTopDown()
            .onEnter { it.name !in setOf("build", ".gradle", ".git", ".tmp") }
            .filter { it.isDirectory && it.name == "kotlin" && it.parentFile.parentFile.name == "src" && accepts(it.parentFile.name) }
            .map { it.relativeTo(root).invariantSeparatorsPath }
            .sorted()
            .toList()

    fun production(root: File): List<String> = roots(root) { it in setOf("main", "debug", "release") }

    fun tests(root: File): List<String> = roots(root) { it.startsWith("test") }
}
