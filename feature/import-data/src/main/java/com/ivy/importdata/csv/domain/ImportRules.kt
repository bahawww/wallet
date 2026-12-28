package com.ivy.importdata.csv.domain

import com.ivy.base.model.TransactionType
import com.ivy.importdata.csv.DateMetadata
import com.ivy.importdata.csv.ImportField
import com.ivy.importdata.csv.ImportMapping
import com.ivy.importdata.csv.TrnTypeMetadata
import com.ivy.legacy.domain.deprecated.logic.csv.model.ImportType
import com.ivy.wallet.domain.deprecated.logic.csv.model.RowMapping
import kotlinx.collections.immutable.toImmutableMap
import java.time.LocalDateTime

/** Column names of a file which stand for a field, in the order in which the fields take their column. */
private val ColumnNames: Map<ImportField, List<String>> = linkedMapOf(
    ImportField.Amount to listOf("amount", "jumlah", "nominal", "mutasi", "nilai"),
    ImportField.Type to listOf("type", "tipe", "jenis", "d/k"),
    ImportField.Date to listOf("date", "tanggal", "tgl", "waktu"),
    ImportField.Account to listOf("account", "akun", "dompet", "wallet"),
    ImportField.ToAccount to listOf("to account", "ke akun", "ke dompet"),
    ImportField.Title to listOf("title", "name", "nama", "keterangan", "uraian"),
    ImportField.Category to listOf("category", "kategori", "grup"),
    ImportField.Note to listOf("note", "description", "catatan", "memo"),
    ImportField.Currency to listOf("currency", "mata uang"),
    ImportField.Received to listOf("receive amount"),
    ImportField.ToCurrency to listOf("receive currency"),
)

/** The column of each field by its name: a whole name first, then a name which holds it. A column is used once. */
fun guessColumns(header: List<String>): Map<ImportField, Int> {
    val names = header.map { it.trim().lowercase() }
    val columns = mutableMapOf<ImportField, Int>()
    fun take(matches: (column: String, word: String) -> Boolean) {
        ColumnNames.forEach { (field, words) ->
            if (field in columns) return@forEach
            val index = words.firstNotNullOfOrNull { word ->
                names.indices.firstOrNull { it !in columns.values && matches(names[it], word) }
            }
            if (index != null) columns[field] = index
        }
    }
    take { column, word -> column == word }
    take { column, word -> word in column }
    return columns
}

/** The columns of an app, as far as this file has them. */
fun appColumns(app: ImportType, mapping: RowMapping, width: Int): Map<ImportField, Int> = listOf(
    ImportField.Amount to mapping.amount,
    ImportField.Type to if (app == ImportType.FORTUNE_CITY) mapping.category else mapping.type,
    ImportField.Date to mapping.date,
    ImportField.Account to mapping.account,
    ImportField.ToAccount to mapping.toAccount,
    ImportField.Received to mapping.toAmount,
    ImportField.ToCurrency to mapping.toAccountCurrency,
    ImportField.Title to mapping.title,
    ImportField.Category to mapping.category,
    ImportField.Note to mapping.description,
    ImportField.Currency to mapping.accountCurrency,
).mapNotNull { (field, index) -> index?.takeIf { it < width }?.let { field to it } }.toMap()

/** The mapping of a file which was just opened. [app] is null for any CSV file. */
fun initialMapping(
    rows: List<List<String>>,
    app: ImportType?,
    appMapping: RowMapping?,
    words: TrnTypeMetadata,
): ImportMapping {
    val header = rows.first()
    val columns = if (app != null && appMapping != null) {
        appColumns(app, appMapping, header.size)
    } else {
        guessColumns(header)
    }
    return ImportMapping(
        columns = columns.toImmutableMap(),
        multiplier = 1,
        receivedMultiplier = 1,
        date = dateOrder(rows.drop(1), columns[ImportField.Date]),
        isMinusType = app == ImportType.MONEFY,
        words = words,
        accountId = null,
    )
}

/** Another file keeps what was chosen for columns which it names the same. */
fun ImportMapping.movedTo(old: List<String>, new: List<String>, initial: ImportMapping): ImportMapping {
    val kept = columns.mapNotNull { (field, index) ->
        val at = old.getOrNull(index)?.let(new::indexOf) ?: -1
        if (at >= 0) field to at else null
    }.toMap()
    return copy(columns = (initial.columns + kept).toImmutableMap())
}

private val DayAndMonth = Regex("""^\s*(\d{1,2})[/-](\d{1,2})[/-]""")
private const val Months = 12

/** 12/23/26 can only start with the month. Without such a date the day comes first. */
fun dateOrder(rows: List<List<String>>, column: Int?): DateMetadata {
    val isMonthFirst = column != null && rows.any { row ->
        val match = row.getOrNull(column)?.let(DayAndMonth::find)
        match != null && match.groupValues[2].toInt() > Months
    }
    return if (isMonthFirst) DateMetadata.MonthFirst else DateMetadata.DateFirst
}

/** What one row of a file gives with a mapping. Null where it cannot be read. */
data class RowCells(
    val type: TransactionType?,
    val amount: Double?,
    val received: Double?,
    val date: LocalDateTime?,
    val account: String?,
    val toAccount: String?,
    val category: String?,
    val title: String?,
    val note: String?,
    val currency: String?,
    val toCurrency: String?,
)

private const val MinusSign = '\u2212'
private val DottedThousands = Regex("""^[1-9]\d{0,2}(\.\d{3})+$""")

/**
 * Whether every dot of the column separates thousands, as in "28.000". Only asked where the phone writes its decimals
 * with a comma: elsewhere "1.250" keeps its meaning of version 2.0.
 */
fun dotsAreThousands(rows: List<List<String>>, column: Int?): Boolean {
    if (column == null) return false
    val numbers = rows.mapNotNull { row ->
        row.getOrNull(column)?.filter { it.isDigit() || it == '.' || it == ',' }?.takeIf { '.' in it || ',' in it }
    }
    return numbers.isNotEmpty() && numbers.all { DottedThousands.matches(it) }
}

/** Reads rows with one mapping. [app] null = any CSV file, where an unknown type is not an expense. */
class RowReader(
    private val mapping: ImportMapping,
    private val app: ImportType?,
    private val hasDottedThousands: Boolean,
) {
    fun read(row: List<String>): RowCells {
        val amount = amount(row, ImportField.Amount, mapping.multiplier)
        val type = type(row)
        val received = amount(row, ImportField.Received, mapping.receivedMultiplier)?.takeIf { it > 0 }
        val isTransfer = type == TransactionType.TRANSFER
        return RowCells(
            type = type,
            // A transfer may carry only the received amount
            amount = amount?.takeIf { it > 0 } ?: received.takeIf { isTransfer },
            received = received.takeIf { isTransfer },
            date = date(row),
            account = cell(row, ImportField.Account),
            toAccount = cell(row, ImportField.ToAccount),
            category = cell(row, ImportField.Category),
            title = cell(row, ImportField.Title),
            note = cell(row, ImportField.Note),
            currency = cell(row, ImportField.Currency),
            toCurrency = cell(row, ImportField.ToCurrency),
        )
    }

    fun cell(row: List<String>, field: ImportField): String? =
        mapping.columns[field]?.let(row::getOrNull)?.trim()?.takeIf { it.isNotEmpty() }

    fun amount(row: List<String>, field: ImportField, multiplier: Int): Double? {
        val text = cell(row, field) ?: return null
        return parseAmount(if (hasDottedThousands) text.replace(".", "") else text, multiplier)
    }

    fun date(row: List<String>): LocalDateTime? {
        val date = cell(row, ImportField.Date) ?: return null
        // Financisto has the time of day in its second column
        val isSplit = app == ImportType.FINANCISTO && mapping.columns[ImportField.Date] == 0
        val time = if (isSplit) row.getOrNull(1)?.trim().orEmpty() else ""
        return parseDate("$date $time".trim(), mapping.date)
    }

    private fun isNegative(row: List<String>): Boolean =
        cell(row, ImportField.Amount).orEmpty().replace(MinusSign, '-').contains('-')

    private fun type(row: List<String>): TransactionType? {
        if (mapping.isMinusType) return bySign(row)
        val text = cell(row, ImportField.Type)?.replace(MinusSign, '-')
        val isCategory = mapping.columns[ImportField.Type] == mapping.columns[ImportField.Category]
        return when {
            app == ImportType.FORTUNE_CITY && isCategory ->
                if (text.equals("income", ignoreCase = true)) TransactionType.INCOME else TransactionType.EXPENSE

            else -> text?.let { parseTransactionType(it, mapping.words) } ?: unknownType(row, text)
        }
    }

    /** The rules of version 2.0 for the files of other apps. */
    private fun unknownType(row: List<String>, text: String?): TransactionType? = when {
        app == null -> null
        app == ImportType.FINANCISTO -> bySign(row)
        app == ImportType.FORTUNE_CITY || text == null -> TransactionType.EXPENSE
        else -> null
    }

    private fun bySign(row: List<String>): TransactionType =
        if (isNegative(row)) TransactionType.EXPENSE else TransactionType.INCOME
}
