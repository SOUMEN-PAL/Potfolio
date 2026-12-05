// Colours, the two bundled typefaces and every text style. The fonts are this module's resources.
plugins {
    id("potfolio.compose.library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(libs.compose.components.resources)
        }
    }
}

// index.html preloads the fonts from composeResources/<this package>/font/, so a change here
// needs the same change there.
compose.resources {
    packageOfResClass = "com.devbot.potfolio.shared.designsystem.resources"
}
