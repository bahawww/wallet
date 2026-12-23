package com.ivy.ui.time

import java.util.Locale

private val MonthFirstLanguages = setOf("en", "zh", "mn")

/** Turns "MMM d, yyyy" into "d MMM yyyy" for the languages that put the day first. */
fun String.inLocalOrder(locale: Locale): String = if (locale.language in MonthFirstLanguages) {
    this
} else {
    replace(Regex("(MMM+) d,?"), "d $1")
}
