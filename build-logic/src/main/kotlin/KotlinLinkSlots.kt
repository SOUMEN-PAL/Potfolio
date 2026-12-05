import org.gradle.api.Project
import org.gradle.api.services.BuildService
import org.gradle.api.services.BuildServiceParameters
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.targets.js.ir.KotlinJsIrLink

/**
 * Lets two Kotlin/JS or Kotlin/Wasm links run at a time. Each one links all of Compose and they
 * share the Kotlin daemon's heap (kotlin.daemon.jvmargs), which runs out when every module with
 * tests links its test executable at once.
 */
abstract class KotlinLinkSlots : BuildService<BuildServiceParameters.None>

internal fun Project.limitConcurrentLinks() {
    val slots = gradle.sharedServices.registerIfAbsent("kotlinLinkSlots", KotlinLinkSlots::class.java) {
        maxParallelUsages.set(2)
    }
    tasks.withType<KotlinJsIrLink>().configureEach { usesService(slots) }
}
