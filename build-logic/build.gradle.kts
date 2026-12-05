plugins {
    `kotlin-dsl`
}

dependencies {
    // compileOnly: the main build puts these plugins on the classpath itself (root build.gradle.kts).
    compileOnly(libs.kotlin.gradlePlugin)
    compileOnly(libs.compose.gradlePlugin)
    compileOnly(libs.composeCompiler.gradlePlugin)
}

gradlePlugin {
    plugins {
        register("kmpLibrary") {
            id = "potfolio.kmp.library"
            implementationClass = "KmpLibraryConventionPlugin"
        }
        register("composeLibrary") {
            id = "potfolio.compose.library"
            implementationClass = "ComposeLibraryConventionPlugin"
        }
        register("feature") {
            id = "potfolio.feature"
            implementationClass = "FeatureConventionPlugin"
        }
        register("moduleRules") {
            id = "potfolio.module.rules"
            implementationClass = "ModuleRulesPlugin"
        }
    }
}
