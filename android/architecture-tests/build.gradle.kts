plugins {
    id("hannun.kotlin-jvm")
}

dependencies {
    // Rules are written against source text, so no production module is on the classpath.
    testImplementation(libs.konsist)
}
