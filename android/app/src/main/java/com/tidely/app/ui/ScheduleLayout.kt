package com.tidely.app.ui

/**
 * Tide-day cards stay readable only while each column is wide enough for a
 * HIGH/LOW badge, a clock time, and a height on one line.
 *
 * Breakpoints match the web schedule grid: one column on compact phones,
 * two columns until the layout is wide enough for four cards of at least
 * ~220px, then four columns.
 */
fun scheduleColumnCount(widthDp: Int): Int = when {
    widthDp < 420 -> 1
    widthDp < 1100 -> 2
    else -> 4
}
