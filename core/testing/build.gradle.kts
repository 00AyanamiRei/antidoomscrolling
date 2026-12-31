plugins {
    id("jvm-library")
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    api(project(":core-common"))
    api(project(":core-time"))
    api(project(":core-pool"))
    api(project(":application"))
    api(libs.kotlinx.serialization.json)
    api(libs.kotlinx.coroutines.core)
    api(libs.kotlinx.coroutines.test)
    api(platform(libs.junit.bom))
    api(libs.junit.jupiter)
}
