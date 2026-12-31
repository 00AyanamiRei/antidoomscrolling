plugins {
    id("android-library")
}

android {
    namespace = "app.antidoomscrolling.platform.crypto"
    compileSdk = 36
}

dependencies {
    api(project(":core-common"))
    api(project(":core-crypto"))
    implementation(libs.androidx.core.ktx)
}
