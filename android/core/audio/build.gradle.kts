import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.library")
    id("org.jlleitschuh.gradle.ktlint")
}
android {
    namespace = "app.hannun.core.audio"
    compileSdk = 37
    defaultConfig { minSdk = 26 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            it.useJUnitPlatform()
            it.systemProperty("robolectric.dependency.repo.url", "https://repo.maven.apache.org/maven2")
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
    implementation(libs.coroutines.android)
    implementation(libs.media3.exoplayer)
    testImplementation(project(":core:testing"))
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.17")
    testRuntimeOnly("org.junit.vintage:junit-vintage-engine")
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.register("prepareAudioDependencies") {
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
