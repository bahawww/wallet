package com.ivy.importdata.csv.domain

import com.ivy.base.model.TransactionType
import com.ivy.base.parseDecimal
import com.ivy.importdata.csv.CSVRow
import com.ivy.importdata.csv.ColumnMapping
import com.ivy.importdata.csv.DateMetadata
import com.ivy.importdata.csv.TrnTypeMetadata
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

// region Parse amount
fun parseAmount(
    value: String,
    metadata: Int // a broken multiplier
): Double? = tryParse {
    val multiplier = when (metadata) {
        -10_000 -> 0.0001
        -1_000 -> 0.001
        -100 -> 0.01
        -10 -> 0.1
        10 -> 10.0
        100 -> 100.0
        1_000 -> 1_000.0
        1_0000 -> 10_000.0
        else -> 1.0
    }
    val double = parsePositiveDouble(value) ?: return@tryParse null
    abs(double * multiplier)
}

private fun parsePositiveDouble(string: String): Double? = string
    .replace(Regex("\\p{L}+\\.?"), "") // currency codes and symbols like "Rs."
    .filter { it.isDigit() || it == '.' || it == ',' }
    .parseDecimal()
// endregion

fun parseTransactionType(
    value: String,
    metadata: TrnTypeMetadata
): TransactionType? {
    fun String.tryMeta(metaContains: String): Boolean {
        return metaContains.isNotBlank() &&
            this.contains(metaContains.trim(), ignoreCase = true)
    }

    return tryParse {
        val cleaned = value.filter { it.isLetterOrDigit() || it == '+' || it == '-' }
        with(cleaned) {
            when {
                tryMeta(metadata.expense) -> TransactionType.EXPENSE
                tryMeta(metadata.income) -> TransactionType.INCOME
                tryMeta(metadata.transfer ?: "") -> TransactionType.TRANSFER
                cleaned.contains("income", ignoreCase = true) -> TransactionType.INCOME
                cleaned.contains("expense", ignoreCase = true) -> TransactionType.EXPENSE
                cleaned.contains("transfer", ignoreCase = true) -> TransactionType.TRANSFER
                cleaned.toDoubleOrNull()?.let { it > 0 } == true -> TransactionType.INCOME
                cleaned.toDoubleOrNull()?.let { it < 0 } == true -> TransactionType.EXPENSE
                else -> null
            }
        }
    }
}

// region Parse Date
fun parseDate(
    value: String,
    metadata: DateMetadata
): LocalDateTime? = parseIsoDate(value.trim()) ?: tryParse {
    val cleanedValue = value.filter {
        it.isLetterOrDigit() || it == '-' || it == '/' || it == ':' || it == ' '
    }.trim()

    possibleDateFormats(metadata).firstNotNullOfOrNull { format ->
        val formatter = DateTimeFormatter.ofPattern(format, Locale.ENGLISH)
        tryParse { LocalDateTime.parse(cleanedValue, formatter) }
            ?: tryParse { LocalDate.parse(cleanedValue, formatter).atStartOfDay() }
    }
}

/** ISO-8601, which includes what Wallet itself exports. */
private fun parseIsoDate(value: String): LocalDateTime? =
    tryParse { LocalDateTime.parse(value) }
        ?: tryParse {
            OffsetDateTime.parse(value)
                .atZoneSameInstant(ZoneId.systemDefault())
                .toLocalDateTime()
        }
        ?: tryParse { LocalDate.parse(value).atStartOfDay() }

// A single pattern letter reads one or two digits: 1/2/2020 and 01/02/2020
private fun possibleDateFormats(metadata: DateMetadata): List<String> {
    val dates = when (metadata) {
        DateMetadata.DateFirst -> listOf(
            "d/M/yyyy",
            "d-M-yyyy",
            "d MMM yyyy",
            "yyyy/d/M",
            "yyyy-d-M",
            "yyyy d MMM",
        )

        DateMetadata.MonthFirst -> listOf(
            "M/d/yyyy",
            "M-d-yyyy",
            "MMM d yyyy",
            "yyyy/M/d",
            "yyyy-M-d",
            "yyyy MMM d",
        )
    }
    return dates.flatMap { listOf("$it H:mm:ss", "$it H:mm", it) }
}
// endregion

fun parseAccount(
    value: String,
    metadata: Unit,
): String? = notBlankTrimmedString(value)

fun parseAccountCurrency(
    value: String,
    metadata: Unit,
): String? = notBlankTrimmedString(value)

fun parseToAccount(
    value: String,
    metadata: Unit
): String? = notBlankTrimmedString(value)

fun parseToAccountCurrency(
    value: String,
    metadata: Unit
): String? = notBlankTrimmedString(value)

fun parseCategory(
    value: String,
    metadata: Unit
): String? = notBlankTrimmedString(value)

fun parseTitle(
    value: String,
    metadata: Unit
): String? = notBlankTrimmedString(value)

fun parseDescription(
    value: String,
    metadata: Unit
): String? = notBlankTrimmedString(value)

fun <M> CSVRow.extractValue(
    mapping: ColumnMapping<M>
): String {
    return try {
        values[mapping.index]
    } catch (e: Exception) {
        ""
    }
}

// region Util
private fun notBlankTrimmedString(value: String): String? =
    value.trim().takeIf { it.isNotBlank() }

private fun <T> tryParse(block: () -> T): T? = try {
    block()
} catch (e: Exception) {
    null
}
// endregion
