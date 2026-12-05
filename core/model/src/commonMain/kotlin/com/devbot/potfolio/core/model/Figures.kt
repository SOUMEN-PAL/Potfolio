package com.devbot.potfolio.core.model

/** A public coding profile and a few of its numbers. */
data class CodingProfile(val site: String, val handle: String, val url: String, val stats: List<Pair<String, String>>)

/** The appendix: how I work through a problem, and where the practice lives. */
data class PracticeFigure(val title: String, val intro: String, val questions: List<String>, val profiles: List<CodingProfile>)

/** One layer of the app's module graph, top (hosts) to bottom (common). */
data class ModuleLayer(val level: String, val modules: List<String>, val note: String, val highlight: Boolean = false)

/** One feature module of the backend: what it holds, what it may import, and whether it's built yet. */
data class ServerFeature(val name: String, val holds: String, val imports: List<String>, val built: Boolean)

/** How I structure an app and a backend — patterns only, no product internals. */
data class StructureFigure(
    val title: String,
    val intro: String,
    val appTitle: String,
    val appLayers: List<ModuleLayer>,
    val appRules: List<String>,
    val serverTitle: String,
    val serverClients: List<Pair<String, String>>,
    val serverShell: Pair<String, String>,
    val serverFeatures: List<ServerFeature>,
    val serverFoundations: List<Pair<String, String>>,
    val serverRules: List<String>,
)

/**
 * The frame-timing figure. The headline [stats] are measured; the bars are a schematic of the
 * pattern (see [caption]), drawn deterministically so the figure is the same on every load.
 */
data class PerfFigure(
    val title: String,
    val intro: String,
    val beforeLane: String,
    val afterLane: String,
    val beforeNote: String,
    val stats: List<Pair<String, String>>,
    val caption: String,
)

/** One band of the BLE stack diagram; two [boxes] side by side for the per-platform layer. */
data class BleLayer(val label: String, val boxes: List<String>, val note: String, val highlight: Boolean = false)

data class DesignNote(val title: String, val body: String)

/** The BLE showcase, kept general enough to be public: patterns, not product internals. */
data class BleShowcase(
    val title: String,
    val intro: String,
    val layers: List<BleLayer>,
    val lifecycle: List<Pair<String, String>>,
    val commandLoop: String,
    val failurePath: String,
    val installerFlow: List<String>,
    val customerFlow: List<String>,
    val notes: List<DesignNote>,
)
