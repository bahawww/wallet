package com.ivy.legacy.domain.deprecated.logic.csv

import com.ivy.base.legacy.Transaction
import com.ivy.base.model.TransactionType
import com.ivy.base.parseDecimal
import com.ivy.base.time.TimeConverter
import com.ivy.data.backup.ImportResult
import com.ivy.wallet.domain.deprecated.logic.csv.model.RowMapping
import com.opencsv.CSVParserBuilder
import com.opencsv.CSVReaderBuilder
import com.opencsv.ICSVParser
import com.opencsv.validators.LineValidator
import com.opencsv.validators.RowValidator
import timber.log.Timber
import java.io.StringReader
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID
import javax.inject.Inject
import kotlin.math.absoluteValue

class CSVImporter @Inject constructor(
    private val store: ImportStore,
    private val timeConverter: TimeConverter,
) {

    private var dateTimePatterns = supportedDateTimePatterns
    private var dateOnlyPatterns = supportedDateOnlyPatterns

    suspend fun import(
        csv: String,
        rowMapping: RowMapping,
        onProgress: suspend (progressPercent: Double) -> Unit,
    ): ImportResult {
        val csvReader = CSVReaderBuilder(StringReader(csv))
            // RFC 4180: a backslash is an ordinary character
            .withCSVParser(CSVParserBuilder().withEscapeChar(ICSVParser.NULL_CHARACTER).build())
            .withLineValidator(object : LineValidator {
                override fun isValid(line: String?): Boolean {
                    return true
                }

                override fun validate(line: String?) {
                    // do nothing
                }
            })
            .withRowValidator(object : RowValidator {
                override fun isValid(row: Array<out String>?): Boolean {
                    return true
                }

                override fun validate(row: Array<out String>?) {
                    // do nothing
                }
            })
            .build()

        return import(csvReader.readAll().map { it.toList() }, rowMapping, onProgress)
    }

    /** [rows] as the caller has read them, the header first. */
    suspend fun import(
        rows: List<List<String>>,
        rowMapping: RowMapping,
        onProgress: suspend (progressPercent: Double) -> Unit,
    ): ImportResult {
        val data = rows.drop(1)

        // 01/05 is ambiguous alone, but 01/13 in the same file tells the order of day and month
        val dates = data.mapNotNull { it.dateString(rowMapping)?.takeIf(String::isNotBlank) }
        dateTimePatterns = supportedDateTimePatterns.fittingFirst(dates) { parseDateTime(it) }
        dateOnlyPatterns = supportedDateOnlyPatterns.fittingFirst(dates) { parseDateOnly(it) }

        val draft = store.draft()
        val reads = data.mapIndexed { index, row ->
            onProgress(index / data.size.toDouble() / 2)
            // Checked before mapping, so a skipped row creates no account or category
            val rowId = parseId(row.extract(rowMapping.id))
            if (rowId != null && store.isKnown(draft, rowId)) {
                RowRead.Known
            } else {
                read(draft, row, rowMapping)
            }
        }

        // Some importers require postprocessing transactions
        // Example: Financisto separates in and out transfers
        return store.save(draft, data, reads, rowMapping.joinTransactions, onProgress)
    }

    @Suppress("ReturnCount", "CyclomaticComplexMethod")
    private fun read(
        draft: ImportDraft,
        row: List<String>,
        rowMapping: RowMapping
    ): RowRead {
        val type = mapType(
            row = row,
            rowMapping = rowMapping
        )
        val isTransfer = type == TransactionType.TRANSFER

        val csvAmount = mapAmount(
            row.extract(if (isTransfer) rowMapping.transferAmount else rowMapping.amount)
        )
        // Cannot save transactions with zero amount
        val amount = csvAmount?.absoluteValue?.takeIf { it > 0 }
            ?: return RowRead.Failed(FailReason.Amount)

        val dateTime = mapDate(
            rowMapping = rowMapping,
            dateString = row.dateString(rowMapping)
        )
        val dueDate = mapDate(
            rowMapping = rowMapping,
            dateString = row.extract(rowMapping.dueDate)
        )
        val unreadableDate = dateTime == null && !row.extract(rowMapping.date).isNullOrBlank() ||
            dueDate == null && !row.extract(rowMapping.dueDate).isNullOrBlank()
        if (unreadableDate || dateTime == null && dueDate == null) {
            // Cannot save transactions without a readable date
            return RowRead.Failed(FailReason.Date)
        }
        if (type == null) return RowRead.Failed(FailReason.Type)

        val toAccount = if (isTransfer) {
            draft.account(
                name = row.extract(rowMapping.toAccount),
                currency = row.extract(rowMapping.toAccountCurrency),
                color = row.extract(rowMapping.toAccountColor)?.toIntOrNull(),
                icon = row.extract(rowMapping.toAccountIcon),
                orderNum = row.extract(rowMapping.toAccountOrderNum)?.toDoubleOrNull()
            )
        } else {
            null
        }
        val account = draft.account(
            name = row.extract(rowMapping.account),
            currency = row.extract(rowMapping.accountCurrency),
            color = row.extract(rowMapping.accountColor)?.toIntOrNull(),
            icon = row.extract(rowMapping.accountIcon),
            orderNum = row.extract(rowMapping.accountOrderNum)?.toDoubleOrNull()
        ) ?: return RowRead.Failed(FailReason.Account)

        val category = draft.category(
            name = row.extract(rowMapping.category),
            color = row.extract(rowMapping.categoryColor)?.toIntOrNull(),
            icon = row.extract(rowMapping.categoryIcon),
            orderNum = row.extract(rowMapping.categoryOrderNum)?.toDoubleOrNull()
        )
        val toAmount = if (isTransfer) mapAmount(row.extract(rowMapping.toAmount)) else null
        val id = parseId(row.extract(rowMapping.id))

        val transaction = rowMapping.transformTransaction(
            Transaction(
                id = id ?: UUID.randomUUID(),
                type = type,
                amount = amount.toBigDecimal(),
                accountId = account.id,
                toAccountId = toAccount?.id,
                toAmount = toAmount?.toBigDecimal() ?: amount.toBigDecimal(),
                dateTime = with(timeConverter) { dateTime?.toUTC() },
                dueDate = with(timeConverter) { dueDate?.toUTC() },
                categoryId = category?.id?.value,
                title = row.extract(rowMapping.title),
                description = row.extract(rowMapping.description)
            ),
            category,
            csvAmount
        )
        return RowRead.Read(transaction, hasId = id != null)
    }

    private fun mapType(
        row: List<String>,
        rowMapping: RowMapping
    ): TransactionType? {
        // Return Expense for intentionally set Type mapping to null
        // Example: Fortune City
        if (rowMapping.type == null) return TransactionType.EXPENSE

        val type = row.extract(rowMapping.type) ?: return null
        // default is expense as some apps only declare transfers
        if (type.isBlank()) return TransactionType.EXPENSE

        return when {
            type.contains("income", ignoreCase = true) -> TransactionType.INCOME
            type.contains("expense", ignoreCase = true) -> TransactionType.EXPENSE
            type.contains("transfer", ignoreCase = true) -> TransactionType.TRANSFER
            else -> {
                // Default to Expense because Financisto messed up its CSV Export
                // and mixes it with another (ignored) column
                if (rowMapping.defaultTypeToExpense) TransactionType.EXPENSE else null
            }
        }
    }

    private fun mapAmount(amount: String?): Double? {
        if (amount == null || amount.isBlank()) return null

        return amount.parseDecimal()
    }

    private fun mapDate(
        rowMapping: RowMapping,
        dateString: String?
    ): LocalDateTime? {
        if (dateString == null || dateString.isBlank()) return null

        if (rowMapping.dateOnlyFormat != null) {
            try {
                return dateString.parseDateOnly(rowMapping.dateOnlyFormat)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        if (rowMapping.dateTimeFormat != null) {
            try {
                return dateString.parseDateTime(rowMapping.dateTimeFormat)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        for (pattern in dateTimePatterns) {
            try {
                return dateString.parseDateTime(dateTimeFormat = pattern)
            } catch (e: Exception) {
            }
        }

        for (pattern in dateOnlyPatterns) {
            try {
                return dateString.parseDateOnly(dateFormat = pattern)
            } catch (e: Exception) {
            }
        }

        val isoFormats = listOf(
            DateTimeFormatter.ISO_DATE_TIME,
            DateTimeFormatter.ISO_INSTANT,
            DateTimeFormatter.ISO_LOCAL_DATE_TIME,
            DateTimeFormatter.ISO_OFFSET_DATE_TIME,
            DateTimeFormatter.ISO_ZONED_DATE_TIME,
            DateTimeFormatter.RFC_1123_DATE_TIME
        )

        for (format in isoFormats) {
            try {
                val parsedDate = LocalDateTime.parse(dateString, format)
                if (parsedDate != null) {
                    return parsedDate
                }
            } catch (e: Exception) {
            }
        }

        Timber.e("Import: Cannot parse $dateString")
        return null
    }

    private fun List<String>.dateString(rowMapping: RowMapping): String? =
        if (rowMapping.timeOnly != null) {
            // date and time are separated in csv, join them with space
            extract(rowMapping.date) + " " + extract(rowMapping.timeOnly)
        } else {
            extract(rowMapping.date)
        }

    private fun List<String>.fittingFirst(
        dates: List<String>,
        parse: String.(pattern: String) -> LocalDateTime
    ): List<String> {
        val (fitting, others) = partition { pattern ->
            dates.all { date -> runCatching { date.parse(pattern) }.isSuccess }
        }
        return fitting + others
    }

    private fun String.parseDateOnly(
        dateFormat: String
    ): LocalDateTime {
        return LocalDate.parse(
            this,
            DateTimeFormatter.ofPattern(dateFormat)
        ).atTime(12, 0)
    }

    private fun String.parseDateTime(
        dateTimeFormat: String
    ): LocalDateTime {
        return LocalDateTime.parse(
            this,
            DateTimeFormatter.ofPattern(dateTimeFormat)
        )
    }

    private fun parseId(idString: String?): UUID? = try {
        idString?.trim()?.let(UUID::fromString)
    } catch (e: IllegalArgumentException) {
        null
    }

    private fun List<String>.extract(index: Int?): String? =
        index?.let { this.getOrNull(index) }

    private companion object {
        val supportedDateTimePatterns = listOf(
            "dd/MM/yyyy HH:mm",
            "dd/MM/yyyy HH:mm:ss",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-dd-MM HH:mm:ss",
            "yyyy/MM/dd HH:mm:ss",
            "MM/dd/yyyy HH:mm:ss",
            "dd/MM/yyyy h:mm a",

            // Fortune City Date variations with 24-h
            "d/M/yyyy HH:mm",
            "d/MM/yyyy HH:mm",
            "dd/M/yyyy HH:mm",
            "dd/MM/yyyy HH:mm",
            "M/d/yyyy HH:mm",
            "M/dd/yyyy HH:mm",
            "MM/d/yyyy HH:mm",
            "MM/dd/yyyy HH:mm",

            // Fortune City Date variations with 12-h (am/pm)
            "d/M/yyyy h:mm a",
            "d/MM/yyyy h:mm a",
            "dd/M/yyyy h:mm a",
            "dd/MM/yyyy h:mm a",
            "M/d/yyyy h:mm a",
            "M/dd/yyyy h:mm a",
            "MM/d/yyyy h:mm a",
            "MM/dd/yyyy h:mm a",

            // Fortune City Date with "-" variations with 24-h
            "d-M-yyyy HH:mm",
            "d-MM-yyyy HH:mm",
            "dd-M-yyyy HH:mm",
            "dd-MM-yyyy HH:mm",
            "M-d-yyyy HH:mm",
            "M-dd-yyyy HH:mm",
            "MM-d-yyyy HH:mm",
            "MM-dd-yyyy HH:mm",

            // Fortune City Date with "-" variations with 12-h (am/pm)
            "d-M-yyyy h:mm a",
            "d-MM-yyyy h:mm a",
            "dd-M-yyyy h:mm a",
            "dd-MM-yyyy h:mm a",
            "M-d-yyyy h:mm a",
            "M-dd-yyyy h:mm a",
            "MM-d-yyyy h:mm a",
            "MM-dd-yyyy h:mm a",

            // More Fortune City Date formats
            "dd-MM-yy H:mm",
            "dd-MM-yy HH:mm",
            "MM-dd-yy H:mm",
            "MM-dd-yy HH:mm",
        )

        val supportedDateOnlyPatterns = listOf(
            "MM/dd/yyyy",
            "yyyy-MM-dd",
            "yyyy/MM/dd",
            "dd/MM/yyyy",
            "d/M/yyyy",
            "M/d/yyyy",
            "d-M-yyyy",
        )
    }
}
