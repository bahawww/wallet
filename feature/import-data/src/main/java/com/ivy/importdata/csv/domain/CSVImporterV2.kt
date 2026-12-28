package com.ivy.importdata.csv.domain

import com.ivy.base.legacy.Transaction
import com.ivy.base.model.TransactionType
import com.ivy.base.time.TimeConverter
import com.ivy.data.backup.ImportResult
import com.ivy.importdata.csv.ImportField
import com.ivy.importdata.csv.ImportMapping
import com.ivy.legacy.domain.deprecated.logic.csv.FailReason
import com.ivy.legacy.domain.deprecated.logic.csv.ImportDraft
import com.ivy.legacy.domain.deprecated.logic.csv.ImportStore
import com.ivy.legacy.domain.deprecated.logic.csv.RowRead
import com.ivy.wallet.domain.deprecated.logic.csv.CSVMapper
import com.ivy.legacy.domain.deprecated.logic.csv.model.ImportType
import com.ivy.wallet.domain.deprecated.logic.csv.model.JoinResult
import java.util.UUID
import javax.inject.Inject

/** Imports a file with the columns which the user sees and can change. */
class CSVImporterV2 @Inject constructor(
    private val store: ImportStore,
    private val timeConverter: TimeConverter,
    private val csvMapper: CSVMapper,
) {

    /**
     * [rows] with the header first. [app] null = any CSV file.
     * [hasDottedThousands] = "28.000" is twenty-eight thousand.
     */
    suspend fun import(
        rows: List<List<String>>,
        mapping: ImportMapping,
        app: ImportType?,
        hasDottedThousands: Boolean,
        onProgress: suspend (progressPercent: Double) -> Unit,
    ): ImportResult {
        val data = rows.drop(1)
        // A Wallet export names its rows, so a second import of it can skip them
        val idColumn = rows.firstOrNull().orEmpty().indexOfFirst { it.equals("ID", true) }
        val reader = RowReader(mapping, app, hasDottedThousands)
        val draft = store.draft()
        val reads = data.mapIndexed { index, row ->
            onProgress(index / data.size.toDouble() / 2)
            val id = row.getOrNull(idColumn)?.let(::parseId)
            if (id != null && store.isKnown(draft, id)) {
                RowRead.Known
            } else {
                read(draft, reader.read(row), mapping.accountId, id)
            }
        }
        return store.save(draft, data, reads, joinOf(app), onProgress)
    }

    @OptIn(ExperimentalStdlibApi::class)
    private fun joinOf(app: ImportType?): (List<Transaction>) -> JoinResult =
        if (app == ImportType.FINANCISTO) {
            csvMapper.mapping(app, null).joinTransactions
        } else {
            { JoinResult(transactions = it, mergedCount = 0) }
        }

    private fun read(draft: ImportDraft, cells: RowCells, fixedAccountId: UUID?, id: UUID?): RowRead {
        val amount = cells.amount
        val date = cells.date
        val type = cells.type
        return when {
            amount == null -> RowRead.Failed(FailReason.Amount)
            date == null -> RowRead.Failed(FailReason.Date)
            type == null -> RowRead.Failed(FailReason.Type)
            else -> {
                val account = if (fixedAccountId != null) {
                    draft.account(fixedAccountId)
                } else {
                    draft.account(cells.account, cells.currency)
                } ?: return RowRead.Failed(FailReason.Account)
                val toAccount = if (type == TransactionType.TRANSFER) {
                    draft.account(cells.toAccount, cells.toCurrency ?: cells.currency)
                } else {
                    null
                }
                val transaction = Transaction(
                    id = id ?: UUID.randomUUID(),
                    type = type,
                    amount = amount.toBigDecimal(),
                    accountId = account.id,
                    toAccountId = toAccount?.id,
                    toAmount = (cells.received ?: amount).toBigDecimal(),
                    dateTime = with(timeConverter) { date.toUTC() },
                    dueDate = null,
                    categoryId = draft.category(cells.category)?.id?.value,
                    title = cells.title,
                    description = cells.note,
                )
                RowRead.Read(transaction, hasId = id != null)
            }
        }
    }

    private fun parseId(value: String): UUID? = try {
        UUID.fromString(value.trim())
    } catch (e: IllegalArgumentException) {
        null
    }
}

/** The fields which the file must give before the import starts. */
fun missingFields(
    rows: List<List<String>>,
    mapping: ImportMapping,
    app: ImportType?,
    isUntouched: Boolean,
    hasDottedThousands: Boolean,
): List<ImportField> {
    val data = rows.drop(1)
    val reader = RowReader(mapping, app, hasDottedThousands)
    val cells by lazy { data.map(reader::read) }
    // The importer of version 2.0 reads more shapes than the check can show
    val needsColumnOnly = app != null && isUntouched
    val needsTypeColumn = app == ImportType.FORTUNE_CITY || app == ImportType.FINANCISTO
    return ImportField.entries.filter { it.isRequired }.filterNot { field ->
        val hasColumn = field in mapping.columns
        when (field) {
            ImportField.Account -> hasColumn || mapping.accountId != null
            ImportField.Type ->
                mapping.isMinusType && ImportField.Amount in mapping.columns ||
                    hasColumn && (needsColumnOnly || needsTypeColumn || cells.any { it.type.isIncomeOrExpense() })

            ImportField.Amount -> hasColumn && (needsColumnOnly || cells.any { it.amount != null })
            else -> hasColumn && (needsColumnOnly || cells.count { it.date != null } * 2 > data.size)
        }
    }
}

private fun TransactionType?.isIncomeOrExpense(): Boolean =
    this == TransactionType.INCOME || this == TransactionType.EXPENSE
