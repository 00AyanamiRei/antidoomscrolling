plugins {
    id("android-library")
}

android {
    namespace = "app.antidoomscrolling.accessibility"
    compileSdk = 36
}

dependencies {
    api(project(":core-common"))
    api(project(":core-pool"))
    api(project(":core-guard"))
    api(project(":application"))
    implementation(libs.androidx.core.ktx)
}
