package com.devbot.potfolio.core.model

data class Portfolio(
    val profile: Profile,
    val principles: List<Principle>,
    val glance: GlanceFigure,
    val perf: PerfFigure,
    val zyneticPhases: List<Phase>,
    val structure: StructureFigure,
    val practice: PracticeFigure,
    val chapters: List<ChapterText>,
    val firstApps: List<Project>,
    val learningProjects: List<Project>,
    val firstPr: Milestone,
    val featuredSdk: Sdk,
    val otherSdks: List<Sdk>,
    val ble: BleShowcase,
    val apps: List<ShippedApp>,
    val nowProjects: List<Project>,
    val writing: List<Entry>,
    val openSource: List<Entry>,
    val platforms: List<String>,
) {
    fun chapter(section: PageSection): ChapterText = chapters.first { it.section == section }

    /** Every side project, oldest first, for the row of phones in Fig. 0. */
    val projectsByDate: List<Project>
        get() = (firstApps + learningProjects + nowProjects).sortedBy { timelinePoint(it.year) ?: Float.MAX_VALUE }
}
