import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.targets.js.nodejs.NodeJsEnvSpec
import org.jetbrains.kotlin.gradle.targets.js.webpack.KotlinWebpack
import org.jetbrains.kotlin.gradle.targets.wasm.binaryen.BinaryenEnvSpec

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

    // As in shared/build.gradle.kts.
    compilerOptions { freeCompilerArgs.add("-Xklib-relative-path-base=${rootDir.absolutePath}") }
}

composeCompiler {
    includeSourceInformation = false
    includeTraceMarkers = false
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

// index.html has the browser fetch the app's script and its two .wasm files ahead, by their names, which webpack makes from
// what is in them. The compatibility build has the script under another name.
tasks.withType<Sync>().matching { it.name == "wasmJsBrowserDistribution" }.configureEach {
    val packed = layout.buildDirectory.dir("kotlin-webpack/wasmJs/productionExecutable")
    filesMatching("index.html") {
        filter { line ->
            if (line.trim() != "var app = [];") return@filter line
            val wasm = packed.get().asFile.list().orEmpty().filter { it.endsWith(".wasm") }.sorted()
            line.replace("[]", wasm.joinToString(prefix = "[", postfix = "]") { "'$it'" })
        }
    }
}
tasks.matching { it.name == "composeCompatibilityBrowserDistribution" }.configureEach {
    val page = layout.buildDirectory.file("dist/composeWebCompatibility/productionExecutable/index.html")
    doLast {
        val file = page.get().asFile
        val html = file.readText()
        check("var app = ['" in html) { "index.html doesn't name the app's files" }
        file.writeText(html.replace("var app = ['", "var app = ['originWasmWebApp.js', '"))
    }
}

// The scenes behind the page are plain scripts that no bundler sees. The production builds carry them minified, by the
// terser that webpack brings with it, at the version in kotlin-js-store/yarn.lock. The dev server has them as written.
val node = the<NodeJsEnvSpec>().executable
val minifyStage = tasks.register<Exec>("minifyStage") {
    dependsOn(":kotlinNpmInstall")
    val script = layout.projectDirectory.file("webpack/minify-stage.cjs")
    val written = layout.projectDirectory.dir("src/webMain/resources/stage")
    val minified = layout.buildDirectory.dir("stage")
    val terser = rootProject.layout.buildDirectory.dir("js/node_modules/terser")
    inputs.files(script, terser.map { it.file("package.json") })
    inputs.dir(written)
    outputs.dir(minified)
    commandLine(
        node.get(),
        script,
        terser.get(),
        written,
        minified.get(),
    )
}

// Of three.js, only what the scenes use, in one file.
val packThree = tasks.register<Exec>("packThree") {
    dependsOn(":kotlinNpmInstall")
    val script = layout.projectDirectory.file("webpack/pack-three.cjs")
    val written = layout.projectDirectory.dir("src/webMain/resources/stage")
    val packed = layout.buildDirectory.dir("three")
    val webpack = rootProject.layout.buildDirectory.dir("js/node_modules/webpack")
    val terser = rootProject.layout.buildDirectory.dir("js/node_modules/terser")
    inputs.files(script, webpack.map { it.file("package.json") }, terser.map { it.file("package.json") })
    inputs.dir(written)
    outputs.dir(packed)
    commandLine(
        node.get(),
        script,
        webpack.get(),
        terser.get(),
        written,
        packed.get(),
    )
}
tasks.withType<Sync>().matching { it.name.endsWith("BrowserDistribution") }.configureEach {
    // Only the ones as written are under stage/ where they come from.
    exclude { it.path.startsWith("stage/") && it.name.endsWith(".js") }
    from(minifyStage) { into("stage") }
    from(packThree) { into("stage/three") }
}

// The toys' loading screen is on the page before the app is, so it must not cost a request for every module: webpack packs them
// into one file, and terser minifies that. The dev server has them as written.
val packLoader = tasks.register<Exec>("packLoader") {
    dependsOn(":kotlinNpmInstall")
    val script = layout.projectDirectory.file("webpack/pack-loader.cjs")
    val written = layout.projectDirectory.dir("src/webMain/resources/loader")
    val packed = layout.buildDirectory.dir("loader")
    val webpack = rootProject.layout.buildDirectory.dir("js/node_modules/webpack")
    val terser = rootProject.layout.buildDirectory.dir("js/node_modules/terser")
    inputs.files(script, webpack.map { it.file("package.json") }, terser.map { it.file("package.json") })
    inputs.dir(written)
    outputs.dir(packed)
    commandLine(
        node.get(),
        script,
        webpack.get(),
        terser.get(),
        written,
        packed.get(),
    )
}
tasks.withType<Sync>().matching { it.name.endsWith("BrowserDistribution") }.configureEach {
    // Only the pictures come from loader/ as they are.
    exclude { it.path.startsWith("loader/") && !it.name.endsWith(".webp") }
    from(packLoader) { into("loader") }
}

// Skia is most of the download, and the page uses a part of it. The production build of the Wasm app gets it without the
// rest: see webpack/trim-skiko.cjs, and webpack.config.d/ for how webpack finds it.
@OptIn(ExperimentalWasmDsl::class)
val wasmOpt = the<BinaryenEnvSpec>().executable
val trimSkiko = tasks.register<Exec>("trimSkiko") {
    dependsOn(":kotlinNpmInstall")
    val script = layout.projectDirectory.file("webpack/trim-skiko.cjs")
    val whole = tasks.named("unpackSkikoRuntimeForWasmJs")
    val app = tasks.named("compileProductionExecutableKotlinWasmJsOptimize")    // has Binaryen installed, too
    val trimmed = layout.buildDirectory.dir("skiko")
    inputs.files(script, whole, app)
    outputs.dir(trimmed)
    commandLine(
        node.get(),
        script,
        wasmOpt.get(),
        layout.buildDirectory.dir("compose/skiko-wasmJs-runtime").get(),
        layout.buildDirectory.file("compileSync/wasmJs/main/productionExecutable/optimized/Potfolio-webApp.wasm").get(),
        trimmed.get(),
    )
}
tasks.withType<KotlinWebpack>().configureEach {
    // A loader isn't among the files that Gradle watches for webpack.
    inputs.file(layout.projectDirectory.file("webpack/skiko-no-tail-call-loader.cjs"))
    if (name.startsWith("wasmJsBrowserProduction")) inputs.files(trimSkiko)
}
