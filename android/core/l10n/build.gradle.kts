plugins { id("hannun.kotlin-jvm") }

tasks.test {
    inputs
        .files(
            rootProject.fileTree(rootDir) {
                include("**/src/**/res/values*/**/*.xml")
                exclude("**/build/**", "**/.gradle/**")
            },
        ).withPropertyName("localizedSourceResources")
    inputs.dir(rootProject.file("../l10n")).withPropertyName("localizationPolicy")
}
val verifyLocalization by tasks.registering {
    group = "verification"
    description = "Validate locale keys, arguments, plurals, terminology and untranslated copy."
    dependsOn(tasks.test)
}
tasks.named("check") { dependsOn(verifyLocalization) }
