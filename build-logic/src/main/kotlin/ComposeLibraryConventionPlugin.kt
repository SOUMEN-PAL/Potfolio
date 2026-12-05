import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/**
 * A browser library with Compose. The page draws everything with foundation + ui and its own
 * design tokens, so Material 3 and lifecycle aren't needed.
 */
class ComposeLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("potfolio.kmp.library")
        pluginManager.apply("org.jetbrains.compose")
        pluginManager.apply("org.jetbrains.kotlin.plugin.compose")
        extensions.configure<KotlinMultiplatformExtension> {
            // Tests of a Compose module run bundled with webpack, which needs an executable binary
            // to load Skiko (CMP-4906). Only :webApp's executable is ever shipped.
            js { binaries.executable() }
            @OptIn(ExperimentalWasmDsl::class)
            wasmJs { binaries.executable() }
            sourceSets.getByName("commonMain").dependencies {
                implementation(library("compose-runtime"))
                implementation(library("compose-foundation"))
                implementation(library("compose-ui"))
            }
        }
    }
}
