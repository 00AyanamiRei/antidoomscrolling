plugins {
    id("android-application")
}

android {
    namespace = "app.antidoomscrolling"
    compileSdk = 36

    defaultConfig {
        applicationId = "app.antidoomscrolling"
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }
}

dependencies {
    implementation(project(":core-common"))
    implementation(project(":core-time"))
    implementation(project(":core-pool"))
    implementation(project(":core-guard"))
    implementation(project(":core-unlock"))
    implementation(project(":core-crypto"))
    implementation(project(":application"))
    implementation(project(":data"))
    implementation(project(":platform-system"))
    implementation(project(":platform-crypto"))
    implementation(project(":service-accessibility"))
    implementation(project(":service-watchdog"))
    implementation(project(":ui"))
    implementation(libs.androidx.core.ktx)
}
