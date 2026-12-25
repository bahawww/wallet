package com.ivy.ui.time

import java.time.chrono.IsoChronology
import java.time.format.DateTimeFormatterBuilder
import java.time.format.FormatStyle
import java.util.Locale

private val MonthFirstLanguages = setOf("en", "zh", "mn")
private val MonthBeforeDay = Regex("(MMM+) d,?")

/** Turns "MMM d, yyyy" into "d MMM yyyy" for the languages that put the day first. */
fun String.inLocalOrder(locale: Locale): String = if (locale.language in MonthFirstLanguages) {
    this
} else {
    replace(MonthBeforeDay, "d $1")
}

private val HoursAndMinutes = Regex("[Hh]([:.])mm")

/** Between hours and minutes: "17.20" in Indonesian, "17:20" in English. */
internal fun hourSeparator(locale: Locale): String {
    val pattern = DateTimeFormatterBuilder.getLocalizedDateTimePattern(
        null,
        FormatStyle.SHORT,
        IsoChronology.INSTANCE,
        locale
    )
    return HoursAndMinutes.find(pattern)?.groupValues?.get(1) ?: ":"
}
