package com.devbot.potfolio.shared.content

import com.devbot.potfolio.core.model.Portfolio

/**
 * schema.org data saying whose site this is (a `ProfilePage` about a `Person`), with their
 * profiles elsewhere as `sameAs`, as JSON for a `<script type="application/ld+json">`.
 */
fun Portfolio.structuredDataJson(siteUrl: String): String {
    val p = profile
    val sameAs = listOfNotNull(p.github.url, p.linkedin.url, p.medium.url) + practice.profiles.map { it.url }
    return json(
        "@context" to "https://schema.org",
        "@graph" to listOf(
            json("@type" to "WebSite", "@id" to "$siteUrl#website", "url" to siteUrl, "name" to p.name),
            json(
                "@type" to "ProfilePage",
                "@id" to "$siteUrl#page",
                "url" to siteUrl,
                "isPartOf" to json("@id" to "$siteUrl#website"),
                "mainEntity" to json("@id" to "$siteUrl#person"),
            ),
            json(
                "@type" to "Person",
                "@id" to "$siteUrl#person",
                "name" to p.name,
                "url" to siteUrl,
                "jobTitle" to p.role,
                "worksFor" to json("@type" to "Organization", "name" to p.company),
                "homeLocation" to json("@type" to "Place", "name" to p.city),
                "email" to p.email,
                "description" to p.story,
                "sameAs" to sameAs,
            ),
        ),
    ).toString()
}

/** [structuredDataJson] in its script tag, safe to put in the page's `<head>`. */
fun Portfolio.structuredDataScript(siteUrl: String): String =
    // "</" would end the script early, so it is written the way JSON allows: "<\/".
    "    <script type=\"application/ld+json\">${structuredDataJson(siteUrl).replace("</", "<\\/")}</script>"

/** A JSON object from its members, in order; values are strings, lists or other [json] objects. */
private fun json(vararg members: Pair<String, Any>): Json = Json(members.toList())

private class Json(val members: List<Pair<String, Any>>) {
    override fun toString(): String = members.joinToString(",", "{", "}") { (key, value) -> "${quote(key)}:${encode(value)}" }

    private fun encode(value: Any): String = when (value) {
        is String -> quote(value)
        is Json -> value.toString()
        is List<*> -> value.joinToString(",", "[", "]") { encode(it!!) }
        else -> error("Can't write ${value::class.simpleName} as JSON")
    }

    private fun quote(s: String): String = buildString(s.length + 2) {
        append('"')
        for (c in s) when {
            c == '"' -> append("\\\"")
            c == '\\' -> append("\\\\")
            c == '\n' -> append("\\n")
            c < ' ' -> append("\\u").append(c.code.toString(16).padStart(4, '0'))
            else -> append(c)
        }
        append('"')
    }
}
