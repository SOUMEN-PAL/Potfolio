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
            implementation(project(":shared"))

            implementation(libs.compose.ui)
        }
    }
}

// Compose draws the page on a canvas, which search engines and link previews can't read. The
// production builds (`wasmJsBrowserDistribution`, `jsBrowserDistribution`, and so the combined
// `composeCompatibilityBrowserDistribution` that scripts/deploy.sh ships) therefore also carry
// the portfolio as plain HTML: :seo renders it from content/Portfolio.kt, and it takes the place
// of the `<!-- seo:… -->` lines in index.html. The dev server leaves those lines as comments.
val seoHtml = project(":seo").layout.buildDirectory.dir("seo")
tasks.withType<Sync>().matching { it.name.endsWith("BrowserDistribution") }.configureEach {
    dependsOn(":seo:jsNodeProductionRun")
    inputs.dir(seoHtml)
    // Locals, so the filter below doesn't capture this script (the configuration cache can't store it).
    val structuredData = seoHtml.map { it.file("structured-data.html").asFile }
    val content = seoHtml.map { it.file("content.html").asFile }
    filesMatching("index.html") {
        filter { line ->
            when (line.trim()) {
                "<!-- seo:structured-data -->" -> structuredData.get().readText().trimEnd()
                "<!-- seo:content -->" -> content.get().readText().trimEnd()
                else -> line
            }
        }
    }
}
