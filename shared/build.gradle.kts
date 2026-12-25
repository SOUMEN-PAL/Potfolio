import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    js {
        browser()
        binaries.executable()
    }
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        browser()
        binaries.executable()
    }
    sourceSets {
        commonMain.dependencies {
            // The portfolio draws everything with foundation + ui and its own
            // design tokens, so Material 3 and lifecycle aren't needed.
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.ui)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.uiToolingPreview)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
    }

    // Error messages name the source file they come from. From here on, not from this computer's root folder: the messages
    // are in the public .wasm.
    compilerOptions { freeCompilerArgs.add("-Xklib-relative-path-base=${rootDir.absolutePath}") }
}

// Names of composables and their places in the source, for Android Studio's Layout Inspector and for traces. Neither can
// look into a web page, and it would download them.
composeCompiler {
    includeSourceInformation = false
    includeTraceMarkers = false
}
