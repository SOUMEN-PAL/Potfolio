// The shell: App() lays out the sheet from the feature modules, passing each chapter its figures,
// and owns what spans the whole page (navigator, construction lines, theme morph, page chrome).
plugins {
    id("potfolio.compose.library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // App(portfolio: Portfolio = Me) shows the type to :webApp
            api(project(":core:model"))
            implementation(project(":core:platform"))
            implementation(project(":shared:content"))
            implementation(project(":shared:designsystem"))
            implementation(project(":shared:motion"))
            implementation(project(":shared:ui"))
            implementation(project(":feature:ble"))
            implementation(project(":feature:chapter"))
            implementation(project(":feature:contact"))
            implementation(project(":feature:glance"))
            implementation(project(":feature:milestone"))
            implementation(project(":feature:notes"))
            implementation(project(":feature:perf"))
            implementation(project(":feature:phases"))
            implementation(project(":feature:practice"))
            implementation(project(":feature:projects"))
            implementation(project(":feature:sdk"))
            implementation(project(":feature:stack"))
            implementation(project(":feature:story"))
            implementation(project(":feature:structure"))
            implementation(project(":feature:title"))
            implementation(project(":feature:work"))
            implementation(libs.compose.uiToolingPreview)
        }
    }
}
