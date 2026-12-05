// The portfolio's content types: what every section is drawn from. Its only Compose is the
// resource handle (DrawableResource) that names each image; that handle brings Skiko into its
// tests, so it builds as a Compose library to get Skiko set up for them.
plugins {
    id("potfolio.compose.library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(libs.compose.components.resources)
        }
    }
}
