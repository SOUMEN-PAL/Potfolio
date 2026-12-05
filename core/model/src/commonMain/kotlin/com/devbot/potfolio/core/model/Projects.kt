package com.devbot.potfolio.core.model

import org.jetbrains.compose.resources.DrawableResource

data class Project(
    val code: String,
    val name: String,
    val year: String,
    val summary: String,
    val stack: String,
    val url: String?,
    /** The blueprint drawing shown for this project when it has no [creative]. */
    val sketch: Sketch? = null,
    val isThisSite: Boolean = false,
    /** Screens from the running app, laid out on a drawing sheet; shown in place of the sketch. */
    val creative: Creative? = null,
    /** The creative's main screen on its own, for the row of phones in Fig. 0. */
    val screen: Screen? = null,
)

/**
 * A project's creative: its screens, captured from the app running on a Pixel emulator, on a
 * small drawing sheet. One per palette, so a dark page never shows a light card.
 */
data class Creative(val light: DrawableResource, val dark: DrawableResource)

/** One screen cut from a creative's main phone (the middle of three, or the first of two), per palette. */
data class Screen(val light: DrawableResource, val dark: DrawableResource)

/** Which side project a blueprint illustration shows (drawn in ui/Illustrations.kt). */
enum class Sketch { Calculator, Quiz, UnitConverter, TipCalculator, Quotes, Marketplace, Stocks, AppLock, Backend }
