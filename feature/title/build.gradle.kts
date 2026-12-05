// The title block, the index line under it, and the two switches.
plugins {
    id("potfolio.feature")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(project(":core:platform"))
        }
    }
}
