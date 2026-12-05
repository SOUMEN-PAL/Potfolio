package com.devbot.potfolio.feature.glance

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.devbot.potfolio.core.model.timelinePoint
import kotlin.math.floor

/** The phone's bezel, and its screen's width ÷ height (the creatives' screens are 269 × 600). */
internal val Bezel = 3.dp
private const val ScreenAspect = 269f / 600f

/**
 * How many phones wide a year's column is: one per phone, but at least two in a year with any, so
 * its moments fit beside them, and just one in a year with none.
 */
private fun phonesWide(count: Int): Int = if (count == 0) 1 else maxOf(count, 2)

/** A chapter marker's diameter. */
internal val MarkerSize = 22.dp

/** The year a date such as "2023" or "Dec 2023" falls in. */
internal fun yearOf(date: String): Int? = timelinePoint(date)?.let { floor(it).toInt() }

/**
 * Where everything in the drawing goes, for one width. Each year is a column as wide as the phones
 * built in it ([phonesWide]), so a busy year gets room and a quiet one doesn't sit empty. Phones
 * sit side by side in their year's column; anything with a month ([x]) runs left to right through
 * its own column.
 */
internal class YearColumns(val width: Dp, val from: Int, val now: Float, projectYears: List<Int>) {
    val years: List<Int> = (from..floor(now).toInt()).toList()
    val counts: List<Int> = years.map { year -> projectYears.count { it == year } }

    /** One phone's share of the width. */
    val unit: Dp = width / counts.sumOf { phonesWide(it) }

    /** The left edge of each column, and the right edge of the last one. */
    val starts: List<Dp> = counts.runningFold(0.dp) { left, n -> left + unit * phonesWide(n) }

    fun column(year: Int): Int = (year - from).coerceIn(0, years.lastIndex)
    fun columnWidth(i: Int): Dp = starts[i + 1] - starts[i]

    /** Where a moment falls: in its year's column, as far across as it is through the year. */
    fun x(t: Float): Dp {
        val i = column(floor(t).toInt())
        return starts[i] + columnWidth(i) * (t - years[i]).coerceIn(0f, 1f)
    }

    /** The left edge of a chapter marker centred on [t], kept inside the drawing. */
    fun markerLeft(t: Float): Dp = (x(t) - MarkerSize / 2).coerceIn(0.dp, width - MarkerSize)

    /** The centre of the [k]th phone in [column]; the column's phones are centred as a group. */
    fun phoneCenter(column: Int, k: Int): Dp =
        starts[column] + (columnWidth(column) - unit * counts[column]) / 2 + unit * (k + 0.5f)

    val phoneW: Dp = min(unit * 0.74f, 72.dp)
    val phoneH: Dp = (phoneW - Bezel * 2) / ScreenAspect + Bezel * 2

    // Top to bottom: the chapter markers, the year band, the phones and their names, then one
    // block for what happened.
    val markerSize = MarkerSize
    val bandTop = markerSize + 8.dp
    val bandH = 6.dp
    val yearTop = bandTop + bandH + 8.dp
    val phoneTop = yearTop + 34.dp
    val nameGap = 8.dp
    val nameH = 32.dp
    val milestoneY = phoneTop + phoneH + nameGap + nameH + 30.dp
    val builtTop = milestoneY + 30.dp
    val barTop = builtTop + 26.dp
    val barH = 20.dp
    val iconsTop = barTop + barH + 10.dp
    val iconSize = 28.dp
    val postsBase = iconsTop + iconSize + 40.dp
    val height = postsBase + 14.dp
}
