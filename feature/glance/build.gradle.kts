// Fig. 0, the page's index: the years, the phones, the job and the chapter markers.
plugins {
    id("potfolio.feature")
}

kotlin {
    sourceSets {
        commonTest.dependencies {
            implementation(project(":shared:content"))
        }
    }
}
