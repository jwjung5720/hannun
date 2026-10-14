plugins {
    id("hannun.kotlin-jvm")
}

dependencies {
    api(project(":core:domain"))
    api(libs.coroutines.test)
    testImplementation(libs.coroutines.test)
}
