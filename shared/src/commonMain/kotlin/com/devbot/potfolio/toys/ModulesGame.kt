package com.devbot.potfolio.toys

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.devbot.potfolio.content.ModulesCopy
import com.devbot.potfolio.content.ModulesVerdict
import com.devbot.potfolio.content.StructureFigure
import com.devbot.potfolio.content.ToySection
import com.devbot.potfolio.stage.Stage

/**
 * What the tower is up to. Each run and each pull has a number, which the scene says with all it reports, so what comes late
 * from an earlier one changes nothing.
 */
@Immutable
internal sealed interface ModulesAct {
    data object Rest : ModulesAct

    /** The cable is on its way, and the build thinks about it. */
    data class Running(val n: Int, val verdict: ModulesVerdict) : ModulesAct

    /** The build has said what it thinks. While [busy], the tower hasn't come to rest yet. */
    data class Judged(val n: Int, val verdict: ModulesVerdict, val busy: Boolean) : ModulesAct

    /** L0 is out, or on its way [back]: [quietly], if the visitor went on to something else, or [then] to a run. */
    data class Leaning(
        val n: Int,
        val back: Boolean = false,
        val quietly: Boolean = false,
        val then: Boolean = false,
    ) : ModulesAct

    /** L0 is in again, and what there is to learn from it is said. */
    data class Standing(val n: Int) : ModulesAct
}

/**
 * All there is to know about the two machines, the app's tower and the server: which of them is shown, what is picked, and how
 * the game goes. The scene shows it, and says what the visitor does there.
 *
 * | act      | a run              | another pair | L0                | a row        | the other half | in time  |
 * |----------|--------------------|--------------|-------------------|--------------|----------------|----------|
 * | Rest     | Running            | Rest         | Leaning           | Rest         | Rest           |          |
 * | Running  |                    | Rest         | Leaning           | Running      | Rest           | Judged   |
 * | Judged   | Running, not busy  | Rest         | Leaning           | Judged       | Judged or Rest | not busy |
 * | Leaning  | back, then Running | Leaning      | back              | back quietly | back quietly   | Standing |
 * | Standing | Running            | Rest         | Leaning           | Rest         | Rest           | Rest     |
 */
@Stable
internal class ModulesState(stage: Stage, private val structure: StructureFigure, private val reduced: Boolean) {
    val layers = ModulesCopy.layers(structure)
    val features = ModulesCopy.features(structure)

    var server by mutableStateOf(false)
        private set

    /** The drawer that is open, and the server's module whose imports are lit. */
    var layer by mutableStateOf<Int?>(ModulesCopy.FeatureLayer)
        private set
    var feature by mutableStateOf<String?>("booking")
        private set

    /** The two ends of the cable. */
    var from by mutableStateOf("wallet")
        private set
    var to by mutableStateOf("bookings")
        private set
    var act by mutableStateOf<ModulesAct>(ModulesAct.Rest)
        private set

    /** What the pointer is on in the scene: "layer,4", "block,wallet", "feature,show" or nothing. */
    private var over by mutableStateOf("")

    /** The row the pointer is on in the list, a layer's or a feature's. */
    private var row = -1
    private var rowFeature = ""

    /** The end that the next block tapped is for. */
    private var next = End.From
    private var count = 0
    private val told = Told(stage, ToySection.Modules.id)
    private val rule = Told(stage, "${ToySection.Modules.id}/rule")

    enum class End { From, To }

    init {
        told.set("layers", layers.joinToString("\n") { "${it.n};${it.name};${it.modules.joinToString(",")};${it.more ?: ""}" })
        told.set("features", features.joinToString("\n") { "${it.name};${it.needs.joinToString(",")};${if (it.built) 1 else 0}" })
        val paths = structure.serverClients.map { it.second }
        told.set("shell", (listOf(structure.serverShell.first) + paths).joinToString(";"))
        told.set("floors", structure.serverFoundations.joinToString("\n") { (name, note) -> "$name;$note" })
        told.set("words", listOf(ModulesCopy.From, ModulesCopy.To, ModulesCopy.Standing).joinToString("\n"))
        told.set("row", row.toFloat())
        told.set("rowFeature", rowFeature)
        rule.set("app", "$from,$to")
        rule.set("both", "booking,identity")
        tell()
    }

    /** The scene starts with this when it is built, for the first time or again. */
    private fun tell() {
        told.set("server", if (server) 1f else 0f)
        rule.set("server", if (server) 1f else 0f)
        told.set("layer", (layer ?: -1).toFloat())
        told.set("feature", feature ?: "")
        told.set("pair", "$from,$to")
        told.set("act", said(act))
    }

    private fun said(act: ModulesAct): String = when (act) {
        is ModulesAct.Rest -> "rest"
        is ModulesAct.Running -> "run,${act.n},${named(act.verdict)}"
        // The cable needs two blocks to be tried on.
        is ModulesAct.Judged ->
            if (act.verdict.kind == ModulesVerdict.Kind.Same) "rest" else "done,${act.n},${named(act.verdict)}"
        is ModulesAct.Leaning -> if (act.back) "back,${act.n}" else "pull,${act.n}"
        is ModulesAct.Standing -> "stand,${act.n}"
    }

    private fun named(verdict: ModulesVerdict) = verdict.kind.name.lowercase()

    val overLayer: Int?
        get() = when (over.substringBefore(',')) {
            "layer" -> over.substringAfter(',').toIntOrNull()
            "block" -> layerOf(over.substringAfter(','))
            else -> null
        }
    val overFeature: String? get() = if (over.startsWith("feature,")) over.substringAfter(',') else null

    val verdict: ModulesVerdict? get() = (act as? ModulesAct.Judged)?.verdict
    val running: Boolean
        get() = when (val act = act) {
            is ModulesAct.Running -> true
            is ModulesAct.Judged -> act.busy
            is ModulesAct.Leaning -> act.then
            else -> false
        }
    val out: Boolean get() = act.let { it is ModulesAct.Leaning && !it.back }
    val returning: Boolean get() = act.let { it is ModulesAct.Leaning && it.back }
    val standing: Boolean get() = act is ModulesAct.Standing

    /** What the dock under the machine says, a word and what is to be said about it. Null when nothing is picked. */
    val dock: Pair<String, String>?
        get() {
            if (server) return features.firstOrNull { it.name == feature }?.let { it.name to it.imports }
            val open = layers.firstOrNull { it.n == layer }
            if (open != null) return open.title to if (standing && open.n == 0) ModulesCopy.Standing else open.note
            return when (val act = act) {
                is ModulesAct.Running -> ModulesCopy.Try to ModulesCopy.pair(from, to)
                is ModulesAct.Judged -> act.verdict.title to if (from == to) act.verdict.text else ModulesCopy.pair(from, to)
                else -> null
            }
        }

    fun show(server: Boolean) {
        if (server == this.server) return
        this.server = server
        over = ""
        when (val act = act) {
            is ModulesAct.Leaning -> this.act = act.copy(back = true, quietly = true, then = false)
            is ModulesAct.Judged -> if (act.busy) rest()
            else -> rest()
        }
        tell()
    }

    /** Opens drawer [n], or closes it. The bottom one is no drawer like the others. */
    fun pick(n: Int) {
        if (n == 0) return pull()
        when (val act = act) {
            is ModulesAct.Leaning -> this.act = act.copy(back = true, quietly = true)
            is ModulesAct.Standing -> rest()
            else -> Unit
        }
        layer = n.takeIf { it != layer }
        tell()
    }

    fun pick(feature: String) {
        this.feature = feature.takeIf { it != this.feature }
        tell()
    }

    /** The pointer is [on] the row of drawer [layer], or off it. It may have come to the next row before it is off the last one. */
    fun hover(on: Boolean, layer: Int) {
        if (on) row = layer else if (row == layer) row = -1
        told.set("row", row.toFloat())
    }

    fun hover(on: Boolean, feature: String) {
        if (on) rowFeature = feature else if (rowFeature == feature) rowFeature = ""
        told.set("rowFeature", rowFeature)
    }

    fun choose(end: End, module: String) =
        if (end == End.From) join(module, to, next = End.To) else join(from, module, next = End.From)

    fun swap() = join(to, from, next = End.From)

    private fun join(from: String, to: String, next: End) {
        this.next = next
        this.from = from
        this.to = to
        // A leaning tower has no verdict that this could make wrong.
        if (act !is ModulesAct.Leaning) rest()
        tell()
    }

    /** Adds the dependency, and has the build try it. */
    fun run() {
        if (server || running) return
        val act = act
        if (act is ModulesAct.Leaning) this.act = act.copy(back = true, quietly = false, then = true) else start()
        tell()
    }

    /** The open drawer closes, unless it was opened while the run [waited]. */
    private fun start(waited: Boolean = false) {
        val verdict = ModulesCopy.verdict(from, to, structure)
        count++
        if (verdict.kind == ModulesVerdict.Kind.Same) {
            act = ModulesAct.Judged(count, verdict, busy = false)
        } else {
            if (!waited) layer = null
            act = ModulesAct.Running(count, verdict)
        }
    }

    /** Pulls out L0, or puts it back. */
    fun pull() {
        if (server) return
        val act = act
        if (act is ModulesAct.Leaning) {
            this.act = act.copy(back = true)
        } else {
            layer = 0
            count++
            this.act = if (reduced) ModulesAct.Standing(count) else ModulesAct.Leaning(count)
        }
        tell()
    }

    private fun rest() {
        act = ModulesAct.Rest
    }

    fun report(name: String, value: String) {
        val n = value.toIntOrNull()
        when (name) {
            "over" -> over = value
            "tap" -> tapped(value)
            "verdict" -> if (act.let { it is ModulesAct.Running && it.n == n }) goOn()
            "ran" -> if (act.let { it is ModulesAct.Judged && it.busy && it.n == n }) goOn()
            "back" -> if (act.let { it is ModulesAct.Leaning && !it.back && it.n == n }) goOn()
            "stands" -> if (act.let { it is ModulesAct.Leaning && it.n == n }) stands(act as ModulesAct.Leaning)
        }
    }

    /** A tap in the scene. Anywhere on a leaning tower puts L0 back. */
    private fun tapped(on: String) {
        if (act is ModulesAct.Leaning && !server) return pull()
        val what = on.substringAfter(',')
        when (on.substringBefore(',')) {
            "feature" -> pick(what)
            "layer" -> what.toIntOrNull()?.let(::pick)
            "block" -> {
                if (layer != null) layer = layerOf(what)
                choose(next, what)
            }
        }
    }

    private fun layerOf(module: String): Int? = layers.firstOrNull { module in it.modules }?.n

    /**
     * For how long, in ms, this act may last at the most; null for as long as it likes. The scene says when it is over, but it
     * stands still while it is out of view, and may not be [there] at all.
     */
    fun patience(there: Boolean): Int? {
        val spare = if (there) Spare else 0
        return when (val act = act) {
            is ModulesAct.Rest -> null
            is ModulesAct.Running -> spare + if (reduced) 0 else thinking(act.verdict)
            is ModulesAct.Judged -> if (act.busy) spare + if (reduced) 0 else RunMillis - thinking(act.verdict) else null
            is ModulesAct.Leaning -> spare + if (act.back) BackMillis else OutMillis
            is ModulesAct.Standing -> LineMillis
        }
    }

    private fun thinking(verdict: ModulesVerdict) = if (verdict.kind == ModulesVerdict.Kind.Pass) PassMillis else FailMillis

    /** To what comes after this act by itself. */
    fun goOn() {
        when (val act = act) {
            is ModulesAct.Rest -> Unit
            is ModulesAct.Running -> this.act = ModulesAct.Judged(act.n, act.verdict, busy = true)
            is ModulesAct.Judged -> this.act = act.copy(busy = false)
            is ModulesAct.Leaning -> if (act.back) stands(act) else this.act = act.copy(back = true)
            is ModulesAct.Standing -> rest()
        }
        tell()
    }

    private fun stands(act: ModulesAct.Leaning) {
        if (act.then) start(waited = act.quietly) else this.act = if (act.quietly) ModulesAct.Rest else ModulesAct.Standing(act.n)
        tell()
    }

    companion object {
        /** When the build has made up its mind, and when the tower has come to rest. The scene goes by the same times. */
        const val PassMillis = 840
        const val FailMillis = 1340
        const val RunMillis = 1800

        /** How long L0 stays out by itself, and how long it takes to go back. */
        const val OutMillis = 3550
        const val BackMillis = 2100
        const val LineMillis = 4600

        /** By how much a slow scene may be late. */
        const val Spare = 700
    }
}
