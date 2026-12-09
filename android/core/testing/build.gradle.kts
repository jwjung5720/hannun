plugins {
    id("hannun.kotlin-jvm")
}

dependencies {
    api(project(":core:domain"))
    api(libs.coroutines.test)
    // The reusable store contract suite lives here so every adapter module can run it.
    api(platform(libs.junit.bom))
    api(libs.junit.jupiter)
    api(libs.kotest.assertions)
}
