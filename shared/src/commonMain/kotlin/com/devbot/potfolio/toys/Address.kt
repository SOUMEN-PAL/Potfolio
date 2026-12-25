package com.devbot.potfolio.toys

/** What the page's address has after its #, empty if there is nothing. */
internal expect fun address(): String

/** Puts [id] there, as a link in the page does: Back leads to the address before it. [onAddress] hears of it. */
internal expect fun setAddress(id: String)

/** Calls [onChange] when that changes, by hand or with Back and Forward, until what this returns is called. */
internal expect fun onAddress(onChange: () -> Unit): () -> Unit

/**
 * Remembers where the reader is when they leave or reload the page, until what this returns is called. [place] says how far down
 * the page that is, or less than 0 if it can't say yet.
 */
internal expect fun keepPlace(place: () -> Float): () -> Unit

/** What was kept for this address, if the page was reloaded or the reader has come back to it from another site. Else -1. */
internal expect fun keptPlace(): Float
