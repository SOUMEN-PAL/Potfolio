package com.devbot.potfolio.content

/** Where an address leads: to a [chapter] of the toy page and, in the Story, to one of its landings, the [stop]. 0 is its start. */
data class ToyPlace(val chapter: ToySection, val stop: Int = 0)

/**
 * Where the [address] after a page's # leads, or null if this page has no such place. A chapter goes by its id, and each landing
 * of the Story by [StoryCopy.Addresses]. The page as plain HTML has chapters of its own (see StaticPage.kt), and a link to one of
 * those comes to where the same is told here.
 */
fun toyPlace(address: String): ToyPlace? {
    ToySection.of(address)?.let { return ToyPlace(it) }
    val stop = StoryCopy.Addresses.indexOf(address) + 1
    if (stop > 0) return ToyPlace(ToySection.Story, stop)
    return PageSection.entries.firstOrNull { it.anchor == address }?.let(::toldAt)
}

private fun toldAt(section: PageSection): ToyPlace = when (section) {
    PageSection.Prologue -> ToyPlace(ToySection.Top)
    PageSection.HelloWorld -> ToyPlace(ToySection.Story, 1)
    PageSection.Learning -> ToyPlace(ToySection.Story, 3)
    PageSection.FirstPr -> ToyPlace(ToySection.Story, 4)
    PageSection.Zynetic -> ToyPlace(ToySection.Story, 5)
    PageSection.UnderTheUi -> ToyPlace(ToySection.Beacon)
    PageSection.WritingItDown, PageSection.Practice -> ToyPlace(ToySection.Notes)
    PageSection.Now -> ToyPlace(ToySection.Story, 7)
}
