package com.devbot.potfolio.content

/** What the last chapter says. Who, where and the addresses come from the [Profile]. */
object ContactCopy {
    const val Heading = "Building something that needs the layers underneath to hold?"
    const val Ask = "I’d like to hear about it."

    /** An address as it may break into two lines: before the "@", and nowhere else. */
    fun parts(email: String): List<String> = email.split(Regex("(?=@)"))

    /** The other ways to reach me, as far as the profile has them. */
    fun links(profile: Profile): List<ContactLink> = listOfNotNull(
        profile.github.url?.let { ContactLink("GitHub", profile.github.label, it) },
        profile.linkedin.url?.let { ContactLink("LinkedIn", profile.linkedin.label, it) },
        profile.medium.url?.let { ContactLink("Medium", profile.medium.label, it) },
        profile.resumeUrl?.let { ContactLink(ToyCopy.Resume, "PDF", it) },
    )

    /** What the chapter's scene shows, for those who can't see it. */
    const val PileScene = "A toy box of parts left over from this page: phones, a lighthouse, a bell, a charging plug, a padlock, " +
        "a rubber duck and more, with a cloud floating over them. The Shake the box button throws them about."

    /** On the box. */
    const val Tape = "Parts left over."
    const val TapeSmall = "Probably fine."
    const val Shake = "Shake the box"
    const val BackToTop = "Back to the top"
    fun who(profile: Profile) = "${profile.name}, ${profile.role}"
    fun where(profile: Profile) = "${profile.city}. ${profile.availability}."

    /** What the tag on each part says, by what the scene calls the part. */
    val Tags: Map<String, String> = buildMap {
        fun from(place: String, vararg parts: String) = parts.forEach { put(it, "Left over from $place") }
        from("Bluetooth", "bluetooth", "plug")
        from("Beacon", "lighthouse", "bell", "lifebuoy", "cloud")
        from("Modules", "L1", "L5", "L7")
        from("EV Charging", "bolt", "ev", "car")
        from("Operations App", "helmet", "ops")
        from("ApyLock", "padlock", "key")
        from("Story", "stamp", "stairs")
        from("Writing", "pencil", "duck", "paper")
        from("Calculator", "equals")
        from("Habito", "habito")
        from("QUOTIFY", "quotify")
        from("Country Quiz", "country_quiz")
        from("Veggito", "veggito")
        from("STOCK UP", "stock_up")
        put("envelope", "For your message")
        put("S", "S, for Soumen")
        put("P", "P, for Pal")
        put("pill", "No idea where this goes")
        put("switch", "Not connected to anything")
        put(Yours, "This one’s yours.")
    }

    /** What the envelope says instead once the address is copied. */
    const val Yours = "yours"

    /** What the small Pip says who has come from [section], where he was found. */
    fun foundIn(section: ToySection): String = when (section) {
        ToySection.Top -> "Found in the opening"
        ToySection.Contact -> "Found in this pile"
        else -> "Found in ${section.label}"
    }
}

/** A key that opens [url]: its [name], and [who] I am there or what it is. */
data class ContactLink(val name: String, val who: String, val url: String)
