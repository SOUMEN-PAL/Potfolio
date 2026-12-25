package com.devbot.potfolio.toys

/**
 * Starts a mail to [address] in the visitor's own mail program. Opened as other links are, in a tab of its own, some browsers
 * would leave that tab behind, empty.
 */
internal expect fun mailTo(address: String)
