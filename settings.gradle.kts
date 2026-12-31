pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "Antidoomscrolling"

include(":core-common")
project(":core-common").projectDir = file("core/common")

include(":core-time")
project(":core-time").projectDir = file("core/time")

include(":core-pool")
project(":core-pool").projectDir = file("core/pool")

include(":core-guard")
project(":core-guard").projectDir = file("core/guard")

include(":core-unlock")
project(":core-unlock").projectDir = file("core/unlock")

include(":core-crypto")
project(":core-crypto").projectDir = file("core/crypto")

include(":application")
project(":application").projectDir = file("application")

include(":core-testing")
project(":core-testing").projectDir = file("core/testing")

include(":data")
project(":data").projectDir = file("adapters/data")

include(":platform-system")
project(":platform-system").projectDir = file("adapters/platform-system")

include(":platform-crypto")
project(":platform-crypto").projectDir = file("adapters/platform-crypto")

include(":service-accessibility")
project(":service-accessibility").projectDir = file("drivers/service-accessibility")

include(":service-watchdog")
project(":service-watchdog").projectDir = file("drivers/service-watchdog")

include(":ui")
project(":ui").projectDir = file("drivers/ui")

include(":app")
project(":app").projectDir = file("app")

include(":architecture-tests")
project(":architecture-tests").projectDir = file("architecture-tests")
