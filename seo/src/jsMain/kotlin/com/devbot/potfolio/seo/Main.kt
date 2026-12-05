package com.devbot.potfolio.seo

import com.devbot.potfolio.shared.content.Me
import com.devbot.potfolio.shared.content.staticHtml
import com.devbot.potfolio.shared.content.structuredDataJson
import com.devbot.potfolio.shared.content.structuredDataScript

/** Where the site is served; its canonical URL. */
private const val SiteUrl = "https://sudo-apt-install-brain.dev/"

/**
 * Writes `content.html` (the page as plain HTML) and `structured-data.html` (its schema.org
 * script) into the folder named by the last command-line argument. :webApp's production builds
 * put them in place of the `seo:` placeholders in index.html.
 */
fun main() {
    val argv: Array<String> = js("process.argv")
    val outDir = argv.last()
    // A JSON mistake would only show up in a search console, so fail the build instead.
    JSON.parse<Any>(Me.structuredDataJson(SiteUrl))
    val fs = js("process.getBuiltinModule('fs')")
    fs.mkdirSync(outDir, js("({ recursive: true })"))
    fs.writeFileSync("$outDir/content.html", Me.staticHtml() + "\n")
    fs.writeFileSync("$outDir/structured-data.html", Me.structuredDataScript(SiteUrl) + "\n")
}
