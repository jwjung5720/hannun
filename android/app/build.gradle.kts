import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jlleitschuh.gradle.ktlint")
}

android {
    namespace = "app.hannun.app"
    compileSdk = 37

    defaultConfig {
        // Placeholder package name (IMPLEMENTATION-DESIGN.md Q6); change before the first store upload.
        applicationId = "app.hannun"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        debug {
            buildConfigField("boolean", "HANNUN_INK_THEME", providers.gradleProperty("hannun.inkTheme").orElse("false").get())
            // en-XA (accented, expanded) and ar-XB (RTL) expose truncation and direction bugs early.
            isPseudoLocalesEnabled = true
        }
        release {
            buildConfigField("boolean", "HANNUN_INK_THEME", "false")
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        create("benchmark") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            it.useJUnitPlatform()
            it.systemProperty("robolectric.dependency.repo.url", "https://repo.maven.apache.org/maven2")
            it.systemProperty("hannun.snapshotRoot", file("src/test/snapshots").absolutePath)
            it.systemProperty(
                "hannun.snapshotOutput",
                layout.buildDirectory
                    .dir("snapshots")
                    .get()
                    .asFile.absolutePath,
            )
            it.systemProperty("hannun.htmlReference", rootProject.file("design-reference").absolutePath)
            it.systemProperty("hannun.updateSnapshots", providers.gradleProperty("hannun.updateSnapshots").orElse("false").get())
            it.inputs.files(fileTree("src/test/snapshots") { include("**/*.png") }).withPropertyName("snapshotBaselines")
            it.inputs.files(rootProject.fileTree("design-reference")).withPropertyName("htmlReference")
            it.jvmArgs("--add-opens=java.base/java.lang=ALL-UNNAMED", "--add-opens=java.base/java.io=ALL-UNNAMED")
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        allWarningsAsErrors.set(true)
    }
}

dependencies {
    implementation(project(":core:domain"))
    implementation(project(":core:data"))
    implementation(project(":core:audio"))
    implementation(project(":core:designsystem"))
    implementation(project(":feature:onboarding"))
    implementation(project(":feature:home"))
    implementation(project(":feature:learn"))
    implementation(project(":feature:result"))
    implementation(project(":feature:settings"))
    implementation(project(":feature:challenge"))
    implementation(project(":feature:passport"))
    implementation(project(":feature:glance"))
    implementation(project(":feature:gallery"))
    implementation(libs.coil.compose)
    implementation(libs.mlkit.text.korean)
    implementation(libs.mlkit.translate)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.coroutines.android)
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.appcompat)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    testImplementation(project(":core:testing"))
    testImplementation(libs.coroutines.test)
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.kotest.assertions)
    testRuntimeOnly(libs.junit.platform.launcher)
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.17")
    testRuntimeOnly("org.junit.vintage:junit-vintage-engine")
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
}

val verifyReleaseTools by tasks.registering {
    group = "verification"
    description = "Prove debug tools and their resource keys are absent from compiled release outputs."
    dependsOn("compileDebugKotlin", "compileReleaseKotlin", "processDebugResources", "processReleaseResources")
    doLast {
        fun classes(variant: String) =
            fileTree(
                layout.buildDirectory.dir(
                    "intermediates/built_in_kotlinc/$variant/compile${variant.replaceFirstChar { it.uppercase() }}Kotlin/classes",
                ),
            ) {
                include("**/*.class")
            }.files
        val debug = classes("debug")
        val release = classes("release")
        check(debug.any { it.name == "DebugClock.class" }) { "Debug fixture class is missing; audit path is invalid" }
        check(release.any { it.name == "AppContainer.class" }) { "Compiled release classes are missing; audit path is invalid" }
        val forbidden = Regex("Debug(Clock|Menu|Preview|Tools|Options).*\\.class")
        check(release.none { forbidden.matches(it.name) }) { "Debug classes leaked into the release variant" }

        fun symbols(variant: String) =
            layout.buildDirectory
                .file(
                    "intermediates/runtime_symbol_list/$variant/process${variant.replaceFirstChar { it.uppercase() }}Resources/R.txt",
                ).get()
                .asFile
                .readText()
        check("string tools_title " in symbols("debug")) { "Debug resource fixture is missing" }
        check(!Regex("string tools_\\w+ ").containsMatchIn(symbols("release"))) { "Debug resource keys leaked into release" }
    }
}
tasks.named("check") { dependsOn(verifyReleaseTools) }
tasks.named("check") { dependsOn(":core:l10n:verifyLocalization") }
tasks.matching { it.name == "assembleRelease" }.configureEach { dependsOn(":core:l10n:verifyLocalization") }
tasks.matching { it.name == "assembleRelease" }.configureEach { dependsOn(":core:data:verifyChallenges") }
