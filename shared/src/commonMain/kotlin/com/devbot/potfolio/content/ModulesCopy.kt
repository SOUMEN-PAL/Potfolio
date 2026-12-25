package com.devbot.potfolio.content

/** One of the app's layers, which is a drawer of the tower: L[n]. [more] says how many modules there are besides those named. */
data class ModulesLayer(val n: Int, val name: String, val note: String, val modules: List<String>, val more: String?) {
    val level: String get() = "L$n"
    val title: String get() = "$level $name"
}

/** One of the server's modules, what it [holds], and the ones it [needs]. */
data class ModulesFeature(val name: String, val holds: String, val needs: List<String>, val built: Boolean) {
    val imports: String = if (needs.isEmpty()) "Imports no other feature" else "Imports " + needs.joinToString()
    val state: String get() = if (built) "Built" else "Planned"
}

/** A half's rules: the [big] one, for the app with a sentence [under] it, and the others. */
data class ModulesRules(val title: String, val big: String, val under: String?, val small: List<String>)

/** What the build says to a dependency. */
data class ModulesVerdict(val kind: Kind, val title: String, val text: String) {
    enum class Kind { Same, Fail, Pass }
}

/** What the Modules chapter says. The facts are Portfolio.kt's; some are worded or set differently here. */
object ModulesCopy {
    const val Halves = "Which one to look at"
    const val App = "The app"
    const val Server = "The server"

    const val Try = "Try a dependency"
    const val Idle = "Choose two modules here, or tap two blocks on the tower."
    const val From = "From"
    const val To = "To"
    const val Add = "Add the dependency"
    const val Swap = "Swap From and To"

    const val Pull = "Pull out L0"
    const val PutBack = "Put it back!"
    const val Standing = "Everything above stands on this one."
    const val TapDrawer = "Tap a drawer"
    const val TapBlock = "Tap a block"

    fun lead(of: StructureFigure): String = of.intro.replace(" — ", ", ")

    fun appTitle(of: StructureFigure): String = "Our EV app: " + of.appTitle.substringAfter(" · ")

    fun serverTitle(of: StructureFigure): String = of.serverTitle.replace(" · ", ": ")

    fun shell(of: StructureFigure): String = of.serverShell.second + "."

    /** The app's layers, the top one first. */
    fun layers(of: StructureFigure): List<ModulesLayer> = of.appLayers.map { layer ->
        val (level, name) = layer.level.split(" · ")
        val (more, modules) = layer.modules.partition { it.startsWith("+") }
        ModulesLayer(level.drop(1).toInt(), name, layer.note, modules, more.firstOrNull())
    }

    /** The server's modules, each above everything it imports. */
    fun features(of: StructureFigure): List<ModulesFeature> = of.serverFeatures
        .sortedBy { ServerOrder.indexOf(it.name) }
        .map { ModulesFeature(it.name, it.holds, it.imports, it.built) }

    fun appRules(of: StructureFigure): ModulesRules {
        val (own, feature, check, plugins) = of.appRules
        val big = feature.substringBefore(". ") + "."
        val small = listOf(own, check, plugins.replace('\'', '’'))
        return ModulesRules("Rules for the app", big, feature.substringAfter(". "), small)
    }

    fun serverRules(of: StructureFigure): ModulesRules {
        val (deployable, packages, down) = of.serverRules
        return ModulesRules("Rules for the server", down, null, listOf(deployable, packages.replace(" · ", ", ")))
    }

    /** What the build says when module [from] is to depend on module [to]. */
    fun verdict(from: String, to: String, of: StructureFigure): ModulesVerdict {
        if (from == to) {
            return ModulesVerdict(ModulesVerdict.Kind.Same, "Pick two different modules", "$from is on both ends of that cable.")
        }
        val layers = layers(of)
        val a = layers.first { from in it.modules }
        val b = layers.first { to in it.modules }
        val (own, feature) = of.appRules
        val fails = b.n > a.n || (a == b && a.n == FeatureLayer)
        val why = when {
            a == b && fails -> "$from and $to are both features. $feature"
            a == b -> "$from and $to are both in ${a.level}. $own"
            fails -> "$to is in ${b.level}, above $from in ${a.level}. $own"
            else -> "$to is in ${b.level}, below $from in ${a.level}. $own"
        }
        return if (fails) {
            ModulesVerdict(ModulesVerdict.Kind.Fail, "The build fails", why)
        } else {
            ModulesVerdict(ModulesVerdict.Kind.Pass, "The build passes", why)
        }
    }

    fun pair(from: String, to: String): String = "$from to $to"

    /** A field for those who can't see it. */
    fun field(label: String, module: String): String = "$label, $module"

    /** Whose modules know nothing of each other. */
    const val FeatureLayer = 5

    private val ServerOrder = listOf("payment", "booking", "review", "show", "theatre", "movie", "identity")
}
