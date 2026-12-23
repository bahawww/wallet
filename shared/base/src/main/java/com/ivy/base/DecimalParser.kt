package com.ivy.base

/** Parses amounts written with either a decimal comma or a decimal point, plus digit grouping. */
fun String.parseDecimal(): Double? {
    val number = filterNot { it.isWhitespace() || it == '\'' }
    val commas = number.count { it == ',' }
    val dots = number.count { it == '.' }
    val normalized = when {
        commas > 0 && dots > 0 && number.lastIndexOf(',') > number.lastIndexOf('.') ->
            number.replace(".", "").replace(',', '.')

        // A single comma is a thousands separator only in the "1,234" shape
        commas == 1 && dots == 0 && (
            number.substringAfter(',').length != ThousandsGroup ||
                number.substringBefore(',').trimStart('-', '+') in listOf("", "0")
            ) -> number.replace(',', '.')

        commas == 0 && dots > 1 -> number.replace(".", "")
        else -> number.replace(",", "")
    }
    return normalized.toDoubleOrNull()
}

private const val ThousandsGroup = 3
