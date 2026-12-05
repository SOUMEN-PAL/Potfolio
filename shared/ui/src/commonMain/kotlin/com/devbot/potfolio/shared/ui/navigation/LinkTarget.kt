package com.devbot.potfolio.shared.ui.navigation

import com.devbot.potfolio.core.model.PageSection
import com.devbot.potfolio.core.model.Project
import com.devbot.potfolio.core.model.ShippedApp

/** Where a link goes: another site (or mailto:), a section of this page, or one item on it. */
sealed interface LinkTarget {
    /** A null [href] is a placeholder: the link renders but does nothing. */
    data class Url(val href: String?) : LinkTarget
    data class Section(val section: PageSection) : LinkTarget

    /** One thing on this page, such as a project's card, marked with [anchor]. */
    data class Item(val id: String) : LinkTarget
}

/** Fig. 0, the page's index. */
val IndexTarget = LinkTarget.Item("index")

/** A project's card, where its creative is. */
val Project.cardTarget: LinkTarget.Item get() = LinkTarget.Item("project ${code}")

/** A shipped app's entry in "Apps I've shipped". */
val ShippedApp.entryTarget: LinkTarget.Item get() = LinkTarget.Item("app ${code}")
