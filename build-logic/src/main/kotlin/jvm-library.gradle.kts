import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.register
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("org.jetbrains.kotlin.jvm")
}

val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    testImplementation(platform(libs.findLibrary("junit-bom").get()))
    testImplementation(libs.findLibrary("junit-jupiter").get())
    testImplementation(libs.findLibrary("kotest-property").get())
    testRuntimeOnly(libs.findLibrary("junit-platform-launcher").get())
}

// JUnit 5 tag expressions do not support wildcards, so list stage and spike tags explicitly.
val pendingTags: Array<String> = (
    (0..6).map { "pending-stage$it" } +
        (1..12).map { "pending-E$it" }
    ).toTypedArray()

tasks.named<Test>("test") {
    useJUnitPlatform {
        excludeTags(*pendingTags)
    }
}

tasks.register<Test>("pendingTest") {
    description = "Runs tests tagged pending-stage* or pending-E*."
    group = "verification"
    val testSourceSet = sourceSets.getByName("test")
    testClassesDirs = testSourceSet.output.classesDirs
    classpath = testSourceSet.runtimeClasspath
    useJUnitPlatform {
        includeTags(*pendingTags)
    }
}
