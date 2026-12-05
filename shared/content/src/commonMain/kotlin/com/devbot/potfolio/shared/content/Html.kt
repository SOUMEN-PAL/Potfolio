package com.devbot.potfolio.shared.content

/** [text] with the characters HTML gives a meaning to written as entities, safe in text and in attributes. */
internal fun esc(text: String): String = buildString(text.length) {
    for (c in text) when (c) {
        '&' -> append("&amp;")
        '<' -> append("&lt;")
        '>' -> append("&gt;")
        '"' -> append("&quot;")
        else -> append(c)
    }
}

/** Writes indented HTML, one element per line, so the generated page stays readable in the build output. */
internal class Html(private var indent: Int) {
    private val out = StringBuilder()

    fun line(html: String) {
        repeat(indent) { out.append("    ") }
        out.append(html).append('\n')
    }

    fun block(open: String, close: String, body: Html.() -> Unit) {
        line(open)
        indent++
        body()
        indent--
        line(close)
    }

    /** An element holding plain [text], escaped. */
    fun text(tag: String, text: String) = line("<$tag>${esc(text)}</$tag>")

    fun h(level: Int, text: String) = text("h$level", text)

    /** A list of [items], each rendered to HTML by [item]. */
    fun <T> list(tag: String, items: List<T>, item: (T) -> String) = block("<$tag>", "</$tag>") {
        items.forEach { line("<li>${item(it)}</li>") }
    }

    override fun toString() = out.toString().trimEnd()
}
