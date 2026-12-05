// Everything that moves: blocks revealing on scroll, parallax, and the light ↔ dark morph.
plugins {
    id("potfolio.compose.library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(project(":core:platform"))
            implementation(project(":shared:designsystem"))
        }
    }
}
