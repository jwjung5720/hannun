plugins {
    id("hannun.kotlin-jvm")
}

dependencies {
    api(libs.coroutines.core)
    testImplementation(project(":core:testing"))
    testImplementation(libs.coroutines.test)
    testImplementation(libs.kotest.property)
}
