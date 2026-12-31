plugins {
    id("android-library")
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "app.antidoomscrolling.platform"
    compileSdk = 36
}

dependencies {
    api(project(":core-common"))
    api(project(":core-time"))
    api(project(":core-pool"))
    api(project(":core-guard"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.serialization.json)
}
