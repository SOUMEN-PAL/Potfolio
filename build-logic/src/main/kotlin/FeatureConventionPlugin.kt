import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/**
 * One section of the page. A feature gets the content types, the design system, motion and the UI
 * kit, and never another feature: when one needs another, the shell passes a composable slot in.
 */
class FeatureConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("potfolio.compose.library")
        extensions.configure<KotlinMultiplatformExtension> {
            sourceSets.getByName("commonMain").dependencies {
                implementation(project(":core:model"))
                implementation(project(":shared:designsystem"))
                implementation(project(":shared:motion"))
                implementation(project(":shared:ui"))
            }
        }
    }
}
