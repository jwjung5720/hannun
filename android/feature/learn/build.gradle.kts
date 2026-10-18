import org.gradle.testing.jacoco.tasks.JacocoCoverageVerification
import org.gradle.testing.jacoco.tasks.JacocoReport
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jlleitschuh.gradle.ktlint")
    jacoco
}

// 0.8.14 officially supports the JDK 25 build runtime.
jacoco { toolVersion = "0.8.14" }

tasks.register("prepareCoverageTools") {
    doLast {
        configurations.getByName("jacocoAgent").resolve()
        configurations.getByName("jacocoAnt").resolve()
    }
}
val reducerClasses =
    fileTree(layout.buildDirectory.dir("intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes")) {
        include("**/LearnReducer.class")
    }
val coverageData = layout.buildDirectory.file("jacoco/testDebugUnitTest.exec")
val learnCoverageReport =
    tasks.register<JacocoReport>("learnCoverageReport") {
        dependsOn("testDebugUnitTest")
        executionData(coverageData)
        classDirectories.setFrom(reducerClasses)
        sourceDirectories.setFrom(files("src/main/kotlin"))
        doFirst { check(!reducerClasses.isEmpty) { "LearnReducer class is missing; coverage cannot be verified" } }
        reports {
            xml.required.set(true)
            html.required.set(true)
        }
    }
val verifyLearnCoverage =
    tasks.register<JacocoCoverageVerification>("verifyLearnCoverage") {
        dependsOn(learnCoverageReport)
        executionData(coverageData)
        classDirectories.setFrom(reducerClasses)
        violationRules {
            rule {
                element = "CLASS"
                includes = listOf("app.hannun.feature.learn.LearnReducer")
                limit {
                    counter = "BRANCH"
                    value = "COVEREDRATIO"
                    minimum = "1.0".toBigDecimal()
                }
            }
        }
    }
tasks.named("check") { dependsOn(verifyLearnCoverage) }
tasks.register("prepareImageDependencies") {
    doLast {
        listOf("debugCompileClasspath", "debugRuntimeClasspath").forEach { name ->
            configurations
                .getByName(name)
                .incoming
                .artifactView {
                    attributes {
                        attribute(
                            org.gradle.api.attributes.Attribute
                                .of("artifactType", String::class.java),
                            "android-classes-jar",
                        )
                    }
                    componentFilter { it !is org.gradle.api.artifacts.component.ProjectComponentIdentifier }
                }.files.files
        }
    }
}
android {
    namespace = "app.hannun.feature.learn"
    compileSdk = 37
    defaultConfig { minSdk = 26 }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    testOptions { unitTests.all { it.useJUnitPlatform() } }
}
kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        allWarningsAsErrors.set(true)
    }
}
dependencies {
    implementation(project(":core:domain"))
    implementation(project(":core:designsystem"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.androidx.activity.compose)
    implementation(libs.coil.compose)
    implementation(libs.androidx.lifecycle.viewmodel)
    testImplementation(project(":core:testing"))
    testRuntimeOnly(libs.junit.platform.launcher)
}
