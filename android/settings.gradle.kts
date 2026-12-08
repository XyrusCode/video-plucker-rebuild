pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "VideoPluckerRebuild"

include(":app")
include(":core:ui")
include(":core:mvi")
include(":core:domain")
include(":core:data")
include(":core:testing")
include(":core:engine")
include(":feature:settings")
include(":feature:pluck")
include(":feature:cookies")
include(":feature:history")
include(":feature:browser")
include(":feature:anime")
