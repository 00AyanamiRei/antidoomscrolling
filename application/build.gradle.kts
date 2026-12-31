plugins {
    id("jvm-library")
}

dependencies {
    api(project(":core-common"))
    api(project(":core-time"))
    api(project(":core-pool"))
    api(project(":core-guard"))
    api(project(":core-unlock"))
    implementation(libs.kotlinx.coroutines.core)

    testImplementation(libs.kotlinx.coroutines.test)
}
