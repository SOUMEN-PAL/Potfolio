import org.jetbrains.kotlin.gradle.targets.js.nodejs.NodeJsExec

// Renders the portfolio as plain HTML for the production builds of :webApp (see its build file):
// a small Node program that runs :shared:content's StaticPage.kt over Me.kt and writes the static
// copy of the page and its structured data. Nothing from here is shipped as code.
plugins {
    alias(libs.plugins.kotlinMultiplatform)
}

kotlin {
    js {
        nodejs()
        binaries.executable()
    }
    sourceSets {
        jsMain.dependencies {
            implementation(project(":core:model"))
            implementation(project(":shared:content"))
        }
    }
}

// The production link drops everything the program doesn't reach, Compose and Skia included,
// which the development link would try to load in Node.
tasks.named<NodeJsExec>("jsNodeProductionRun") {
    val out = layout.buildDirectory.dir("seo")
    args(out.get().asFile.absolutePath)
    // The whole linked program, :shared's content included, so a change there runs it again.
    inputs.files(tasks.named("jsProductionExecutableCompileSync"))
    outputs.dir(out)
}
