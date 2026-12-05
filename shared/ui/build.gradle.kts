// The UI kit every section is built from: rules, text, links, the responsive Split and Grid,
// drawing furniture, construction lines, and the navigator behind every in-page link.
plugins {
    id("potfolio.compose.library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(project(":core:model"))
            implementation(project(":shared:designsystem"))
            implementation(project(":shared:motion"))
        }
    }
}
