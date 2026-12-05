// Convention plugins: every module of the portfolio applies one of these instead of repeating its
// targets and Compose setup. They read the same version catalog as the main build.
dependencyResolutionManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
    }
    versionCatalogs {
        create("libs") {
            from(files("../gradle/libs.versions.toml"))
        }
    }
}

rootProject.name = "build-logic"
