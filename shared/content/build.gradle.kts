// What the page says: Me.kt, and the screenshots and icons it shows. Only the shell and :seo
// read it; features get their content as parameters.
plugins {
    id("potfolio.compose.library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":core:model"))
            implementation(libs.compose.components.resources)
        }
    }
}

compose.resources {
    packageOfResClass = "com.devbot.potfolio.shared.content.resources"
}
