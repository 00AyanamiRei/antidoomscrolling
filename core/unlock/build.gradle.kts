plugins {
    id("jvm-library")
}

dependencies {
    implementation(project(":core-common"))
    implementation(project(":core-time"))
    api(project(":core-crypto"))
}
