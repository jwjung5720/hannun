plugins {
    `kotlin-dsl`
}

dependencies {
    // AGP and KGP must live on the same classpath (same classloader) or KGP cannot see AGP classes.
    implementation(libs.android.gradle.plugin)
    implementation(libs.kotlin.gradle.plugin)
    implementation(libs.kotlin.compose.gradle.plugin)
    implementation(libs.ktlint.gradle.plugin)
    implementation("com.google.devtools.ksp:symbol-processing-gradle-plugin:2.3.12")
}
