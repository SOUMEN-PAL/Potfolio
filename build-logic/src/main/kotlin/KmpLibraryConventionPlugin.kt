import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/**
 * A Kotlin Multiplatform library for the browser: Kotlin/Wasm for modern browsers and Kotlin/JS
 * as the fallback, the two targets the site ships. Code for both goes in `webMain`.
 */
class KmpLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("org.jetbrains.kotlin.multiplatform")
        extensions.configure<KotlinMultiplatformExtension> {
            js { browser() }
            @OptIn(ExperimentalWasmDsl::class)
            wasmJs { browser() }
            sourceSets.getByName("commonTest").dependencies {
                implementation(library("kotlin-test"))
            }
        }
        limitConcurrentLinks()
    }
}
