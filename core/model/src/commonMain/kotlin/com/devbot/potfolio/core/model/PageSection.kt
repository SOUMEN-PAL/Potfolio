package com.devbot.potfolio.core.model

/** The story's chapters, in order. The title block's index links to these. */
enum class PageSection(val number: Int, val title: String) {
    Prologue(0, "Prologue"),
    HelloWorld(1, "Hello, world"),
    Learning(2, "Learning in public"),
    FirstPr(3, "First PR"),
    Zynetic(4, "Joining Zynetic"),
    UnderTheUi(5, "Under the UI"),
    WritingItDown(6, "Writing it down"),
    Now(7, "Now"),
    Practice(8, "Problem solving"),
}
