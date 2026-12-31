plugins {
    id("android-library")
}

android {
    namespace = "app.antidoomscrolling.watchdog"
    compileSdk = 36
}

dependencies {
    api(project(":core-common"))
    api(project(":application"))
    implementation(libs.androidx.core.ktx)
}
