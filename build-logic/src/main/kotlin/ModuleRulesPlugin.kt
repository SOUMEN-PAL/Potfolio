import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.ProjectDependency

/**
 * Fails the build when a module depends on one it mustn't, so a wrong dependency is refused by
 * the build before a reviewer has to spot it. Apply it to the root project.
 *
 * - A module depends only on its own layer or a lower one.
 * - No feature depends on another feature. When one needs another, the shell passes a composable slot in.
 */
class ModuleRulesPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        check(target == target.rootProject) { "potfolio.module.rules belongs on the root project" }
        target.gradle.projectsEvaluated {
            val broken = target.subprojects.flatMap { module ->
                module.configurations.flatMap { configuration ->
                    configuration.dependencies.withType(ProjectDependency::class.java).mapNotNull { dependency ->
                        brokenRule(module.path, dependency.path)?.let { "${module.path} → ${dependency.path} (${configuration.name}): $it" }
                    }
                }
            }.distinct()
            if (broken.isNotEmpty()) {
                throw GradleException("Module dependency rules broken:\n" + broken.joinToString("\n") { "  $it" })
            }
        }
    }
}

/** The layers, lowest first. The same as Fig. 7.2 on the page, minus the layers this site doesn't need. */
private enum class Layer(val modules: String) {
    Core(":core:*"),
    Data(":shared:content"),
    Design(":shared:designsystem, :shared:motion"),
    Ui(":shared:ui"),
    Feature(":feature:*"),
    Shell(":composeApp"),
    Host(":webApp, :seo"),
}

private fun layerOf(path: String): Layer? = when {
    path.startsWith(":core:") -> Layer.Core
    path == ":shared:content" -> Layer.Data
    path == ":shared:designsystem" || path == ":shared:motion" -> Layer.Design
    path == ":shared:ui" -> Layer.Ui
    path.startsWith(":feature:") -> Layer.Feature
    path == ":composeApp" -> Layer.Shell
    path == ":webApp" || path == ":seo" -> Layer.Host
    else -> null
}

private fun brokenRule(from: String, to: String): String? {
    val a = layerOf(from) ?: return "$from isn't in any layer; add it to ModuleRulesPlugin"
    val b = layerOf(to) ?: return "$to isn't in any layer; add it to ModuleRulesPlugin"
    return when {
        b > a -> "${a.name} (${a.modules}) may depend only on its own layer or a lower one, and ${b.name} is higher"
        a == Layer.Feature && b == Layer.Feature -> "no feature depends on another; have the shell pass a composable slot in"
        else -> null
    }
}
