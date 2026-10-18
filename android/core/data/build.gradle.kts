import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.library")
    id("com.google.devtools.ksp")
    id("org.jlleitschuh.gradle.ktlint")
}

android {
    namespace = "app.hannun.core.data"
    compileSdk = 37
    defaultConfig { minSdk = 26 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            it.useJUnit()
            it.jvmArgs("--add-opens=java.base/java.lang=ALL-UNNAMED", "--add-opens=java.base/java.io=ALL-UNNAMED")
            it.systemProperty("robolectric.dependency.repo.url", "https://repo.maven.apache.org/maven2")
            it.systemProperty("hannun.contentRoot", rootProject.file("app/src/main/assets/content/base").absolutePath)
            it.inputs.dir(rootProject.file("app/src/main/assets/content/base")).withPropertyName("bundledContent")
        }
    }
}
kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        allWarningsAsErrors.set(true)
    }
}
ksp { arg("room.schemaLocation", "$projectDir/schemas") }

extensions.configure<com.android.build.api.dsl.LibraryExtension> {
    sourceSets.getByName("test").assets.srcDir("schemas")
    sourceSets.getByName("test").assets.srcDir(rootProject.file("app/src/main/assets"))
}
dependencies {
    implementation(project(":core:domain"))
    implementation(libs.coroutines.android)
    implementation(libs.commons.compress)
    implementation(libs.okhttp)
    implementation(libs.androidx.work.runtime)
    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")
    implementation("androidx.datastore:datastore-preferences:1.2.1")
    testImplementation(project(":core:testing"))
    testImplementation(libs.mockwebserver)
    testImplementation(libs.androidx.work.testing)
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.17")
    testImplementation("androidx.room:room-testing:2.8.5")
}

val verifyContent by tasks.registering {
    group = "verification"
    description = "Validate bundled content with the runtime PackValidator and content regression suite."
    dependsOn("testDebugUnitTest")
}
tasks.named("check") { dependsOn(verifyContent) }
