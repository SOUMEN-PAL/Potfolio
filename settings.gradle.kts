rootProject.name = "Potfolio"

pluginManagement {
    includeBuild("build-logic")
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
    }
}

// Host and build tool
include(":webApp")
include(":seo")

// Shell: lays the page out from the features
include(":composeApp")

// Core: no Compose UI
include(":core:model")
include(":core:platform")

// Shared: content, design system, motion and the UI kit
include(":shared:content")
include(":shared:designsystem")
include(":shared:motion")
include(":shared:ui")

// Features: one per section of the page; no feature depends on another
include(":feature:ble")
include(":feature:chapter")
include(":feature:contact")
include(":feature:glance")
include(":feature:milestone")
include(":feature:notes")
include(":feature:perf")
include(":feature:phases")
include(":feature:practice")
include(":feature:projects")
include(":feature:sdk")
include(":feature:stack")
include(":feature:story")
include(":feature:structure")
include(":feature:title")
include(":feature:work")
