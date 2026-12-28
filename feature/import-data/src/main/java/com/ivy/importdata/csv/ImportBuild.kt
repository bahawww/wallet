package com.ivy.importdata.csv

import com.ivy.base.model.TransactionType
import com.ivy.data.db.entity.AccountEntity
import com.ivy.data.db.entity.CategoryEntity
import com.ivy.data.db.entity.PlannedPaymentRuleEntity
import com.ivy.data.db.entity.TransactionEntity
import com.ivy.importdata.csv.domain.RowReader
import com.ivy.importdata.csv.domain.missingFields
import com.ivy.legacy.domain.deprecated.logic.csv.model.ImportType
import com.ivy.legacy.ui.kit.categoryTile
import com.ivy.legacy.ui.kit.tile
import com.ivy.ui.kit.KitSign
import com.ivy.ui.kit.kitAmount
import com.ivy.ui.kit.kitDate
import com.ivy.ui.kit.model.AccountUi
import com.ivy.ui.kit.model.TileUi
import com.ivy.ui.kit.model.TxUi
import kotlinx.collections.immutable.toImmutableList
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

/** How texts of the file are shown. */
data class ImportFormat(
    val currency: String,
    val locale: Locale,
    val today: LocalDate,
)

/** A file which is open for checking. */
data class CsvDraft(
    val rows: List<List<String>>,
    val app: ImportType?,
    val mapping: ImportMapping,
    /** Untouched columns of an app are imported by the importer of version 2.0. */
    val isUntouched: Boolean,
    val hasDottedThousands: Boolean,
)

private const val PreviewRows = 5
private val Numeric = Regex("""^[-+−]?\d{1,3}([.,]\d+)+$""")

fun CsvDraft.reader(): RowReader = RowReader(mapping, app, hasDottedThousands)

fun CsvDraft.missing(): List<ImportField> = missingFields(rows, mapping, app, isUntouched, hasDottedThousands)

/** Numbers with dots or commas stand at the right: "28.000", not the branch "0412". */
fun rightAligned(rows: List<List<String>>, width: Int): List<Boolean> = List(width) { column ->
    val values = rows.mapNotNull { it.getOrNull(column)?.takeIf(String::isNotEmpty) }
    values.isNotEmpty() && values.all(Numeric::matches)
}

fun CsvDraft.check(accounts: List<AccountEntity>): CheckUi {
    val header = rows.first()
    val preview = rows.drop(1).take(PreviewRows).map { row -> List(header.size) { row.getOrNull(it).orEmpty() } }
    val missing = missing()
    val fields = ImportField.entries.map { field ->
        val minus = field == ImportField.Type && mapping.isMinusType
        val account = accounts.firstOrNull { it.id == mapping.accountId }?.name
        FieldUi(
            field = field,
            value = account?.takeIf { field == ImportField.Account }
                ?: mapping.columns[field]?.let(header::getOrNull),
            isMinus = minus,
            isMatched = field !in missing,
        )
    }
    return CheckUi(
        count = rows.size - 1,
        header = header.toImmutableList(),
        rows = preview.map { it.toImmutableList() }.toImmutableList(),
        rightAligned = rightAligned(preview, header.size).toImmutableList(),
        fields = fields.toImmutableList(),
        details = emptyList<DetailUi>().toImmutableList(),
    )
}

/** The sample of a column: its first value, and for the chosen one what is read from it. */
private fun CsvDraft.sample(field: ImportField, column: Int, format: ImportFormat): String {
    val row = rows.drop(1).firstOrNull { !it.getOrNull(column).isNullOrEmpty() }.orEmpty()
    val text = row.getOrNull(column).orEmpty()
    if (mapping.columns[field] != column) return text
    val reader = reader()
    return when (field) {
        ImportField.Date -> reader.date(row)?.let { kitDate(it.toLocalDate(), format.today, format.locale) }
        ImportField.Amount -> reader.amount(row, field, mapping.multiplier)
            ?.let { kitAmount(it, format.currency, format.locale) }

        ImportField.Received -> reader.amount(row, field, mapping.receivedMultiplier)
            ?.let { kitAmount(it, format.currency, format.locale) }

        else -> null
    } ?: text
}

fun CsvDraft.fieldSheet(field: ImportField, accounts: List<AccountEntity>, format: ImportFormat): FieldSheetUi {
    val header = rows.first()
    val data = rows.drop(1)
    val types = if (field == ImportField.Type) data.map { reader().read(it).type } else emptyList()
    fun word(type: TransactionType, word: String?) = WordUi(type, word.orEmpty(), types.count { it == type })
    return FieldSheetUi(
        field = field,
        options = header.mapIndexed { index, name -> ColumnOptionUi(name, sample(field, index, format)) }
            .toImmutableList(),
        selected = mapping.columns[field].takeUnless {
            field == ImportField.Type && mapping.isMinusType ||
                field == ImportField.Account && mapping.accountId != null
        },
        isMinus = mapping.isMinusType,
        multiplier = when (field) {
            ImportField.Amount -> mapping.multiplier
            ImportField.Received -> mapping.receivedMultiplier
            else -> null
        },
        dateOrder = mapping.date.takeIf { field == ImportField.Date },
        words = if (field == ImportField.Type) {
            listOf(
                word(TransactionType.INCOME, mapping.words.income),
                word(TransactionType.EXPENSE, mapping.words.expense),
                word(TransactionType.TRANSFER, mapping.words.transfer),
            )
        } else {
            emptyList()
        }.toImmutableList(),
        accounts = if (field == ImportField.Account) {
            accounts.map { AccountOptionUi(it.id, it.name, it.tile()) }
        } else {
            emptyList()
        }.toImmutableList(),
        accountId = mapping.accountId,
    )
}

fun AccountEntity.tile(): TileUi = AccountUi(id, name, currency.orEmpty(), color, icon).tile()

fun CategoryEntity.named(currency: String): NamedUi = NamedUi(categoryTile(icon, name), name, null, currency)

/** A skipped row, drawn as the transaction which it would have been. */
fun CsvDraft.skipped(row: List<String>, categories: List<CategoryEntity>, format: ImportFormat): TxUi {
    val cells = reader().read(row)
    val category = categories.firstOrNull { it.name.equals(cells.category, ignoreCase = true) }
    return TxUi(
        id = UUID.randomUUID(),
        type = cells.type ?: TransactionType.EXPENSE,
        title = cells.title,
        category = cells.category,
        tile = categoryTile(category?.icon, cells.title),
        date = cells.date?.toLocalDate() ?: format.today,
        amount = kotlin.math.abs(cells.amount ?: 0.0),
        currency = cells.currency ?: format.currency,
        accountId = null,
        account = null,
    )
}

/** The line of the file, its name or else its first cell, and why it was not read. */
fun CsvDraft.unread(line: Int, row: List<String>, reason: String): UnreadUi {
    val reader = reader()
    return UnreadUi(
        line = line,
        name = reader.cell(row, ImportField.Title) ?: row.firstOrNull { it.isNotBlank() }.orEmpty(),
        reason = reason,
        date = reader.cell(row, ImportField.Date).orEmpty(),
    )
}

/** What the importer has put on each of the accounts which it created. */
fun balances(transactions: List<TransactionEntity>): Map<UUID, Double> {
    val balances = mutableMapOf<UUID, Double>()
    fun add(account: UUID, amount: Double) {
        balances[account] = (balances[account] ?: 0.0) + amount
    }
    transactions.filter { it.dateTime != null }.forEach {
        when (it.type) {
            TransactionType.INCOME -> add(it.accountId, it.amount)
            TransactionType.EXPENSE -> add(it.accountId, -it.amount)
            TransactionType.TRANSFER -> {
                add(it.accountId, -it.amount)
                it.toAccountId?.let { to -> add(to, it.toAmount ?: it.amount) }
            }
        }
    }
    return balances
}

private val BackupDate = DateTimeFormatter.ofPattern("dd/MM/yyyy")

/** The words of the types, in the language of the app. */
data class TypeWords(val income: String, val expense: String, val transfer: String)

private fun TypeWords.of(type: TransactionType): String = when (type) {
    TransactionType.INCOME -> income
    TransactionType.EXPENSE -> expense
    TransactionType.TRANSFER -> transfer
}

private const val BackupAmountColumn = 2
private const val BackupColumns = 8

/** The newest transactions of a backup: Tanggal, Nama, Jumlah, Tipe, Akun, Ke, Kategori, Catatan. */
fun backupRows(
    listed: List<Pair<TransactionEntity, LocalDateTime?>>,
    accounts: List<AccountEntity>,
    categories: List<CategoryEntity>,
    words: TypeWords,
    format: ImportFormat,
): List<List<String>> = listed.sortedByDescending { it.second }.take(PreviewRows).map { (transaction, time) ->
    val account = accounts.firstOrNull { it.id == transaction.accountId }
    listOf(
        time?.format(BackupDate).orEmpty(),
        transaction.title.orEmpty(),
        kitAmount(transaction.amount, account?.currency ?: format.currency, format.locale, KitSign.None),
        words.of(transaction.type),
        account?.name.orEmpty(),
        accounts.firstOrNull { it.id == transaction.toAccountId }?.name.orEmpty(),
        categories.firstOrNull { it.id == transaction.categoryId }?.name.orEmpty(),
        transaction.description.orEmpty(),
    )
}

fun backupAligned(): List<Boolean> = List(BackupColumns) { it == BackupAmountColumn }

fun billRows(
    rules: List<PlannedPaymentRuleEntity>,
    categories: List<CategoryEntity>,
    currencyOf: (UUID) -> String,
): List<NamedUi> = rules.map { rule ->
    val category = categories.firstOrNull { it.id == rule.categoryId }
    val name = rule.title?.takeIf { it.isNotBlank() } ?: category?.name.orEmpty()
    val icon = categoryTile(category?.icon) as? TileUi.Icon
    NamedUi(TileUi.Service(name, icon?.res), name, rule.amount, currencyOf(rule.accountId))
}
