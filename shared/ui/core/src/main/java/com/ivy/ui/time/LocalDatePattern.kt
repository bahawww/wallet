package com.ivy.ui.time

import java.util.Locale

private val MonthFirstLanguages = setOf("en", "zh", "mn")
private val MonthBeforeDay = Regex("(MMM+) d,?")

/** Turns "MMM d, yyyy" into "d MMM yyyy" for the languages that put the day first. */
fun String.inLocalOrder(locale: Locale): String = if (locale.language in MonthFirstLanguages) {
    this
} else {
    replace(MonthBeforeDay, "d $1")
}
