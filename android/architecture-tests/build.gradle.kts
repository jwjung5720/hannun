plugins {
    id("hannun.kotlin-jvm")
}

dependencies {
    // Rules are written against source text, so no production module is on the classpath.
    testImplementation(libs.konsist)
}

tasks.test {
    // Rules read repository source rather than production bytecode. Gradle must track that input.
    inputs
        .files(
            rootProject.fileTree(rootDir) {
                include("**/src/**/*.kt", "**/build.gradle.kts")
                exclude("**/build/**", "**/.gradle/**", "buildSrc/**")
            },
        ).withPropertyName("architectureSources")
        .withPathSensitivity(PathSensitivity.RELATIVE)
}
