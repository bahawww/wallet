package com.ivy.legacy.domain.deprecated.logic.csv

import androidx.compose.ui.graphics.toArgb
import arrow.core.raise.either
import com.ivy.base.legacy.Transaction
import com.ivy.base.model.TransactionType
import com.ivy.base.time.TimeConverter
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.backup.CSVRow
import com.ivy.data.backup.ImportResult
import com.ivy.data.db.DatabaseTransaction
import com.ivy.data.db.dao.read.AccountDao
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.db.dao.read.TransactionDao
import com.ivy.data.db.dao.write.WriteAccountDao
import com.ivy.data.db.dao.write.WriteCategoryDao
import com.ivy.data.db.dao.write.WriteTransactionDao
import com.ivy.data.db.entity.AccountEntity
import com.ivy.data.db.entity.TransactionEntity
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.IconAsset
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.mapper.CategoryMapper
import com.ivy.design.IVY_COLOR_PICKER_COLORS_FREE
import com.ivy.design.l0_system.Green
import com.ivy.design.l0_system.IvyDark
import com.ivy.legacy.utils.toLowerCaseLocal
import com.ivy.wallet.domain.data.IvyCurrency
import com.ivy.wallet.domain.deprecated.logic.csv.model.JoinResult
import com.ivy.wallet.domain.pure.util.nextOrderNum
import kotlinx.collections.immutable.toImmutableList
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject

/** Why a row of a file is not imported. The screen turns it into text. */
object FailReason {
    const val Amount = "amount"
    const val Date = "date"
    const val Type = "type"
    const val Account = "account"
}

/** What a row of a file is, before anything is written. */
sealed interface RowRead {
    /** [hasId] = the file names the row, so only its ID tells whether the app already has it. */
    @Suppress("DataClassTypedIDs") // whether it is named, not an id
    data class Read(val transaction: Transaction, val hasId: Boolean) : RowRead
    data class Failed(val reason: String) : RowRead

    /** The app has a row with this ID. */
    data object Known : RowRead
}

/** Accounts and categories which an import would create. They are only in memory until it writes. */
class ImportDraft(
    accounts: List<AccountEntity>,
    categories: List<Category>,
    private val baseCurrency: String,
) {
    private val accounts = accounts.toMutableList()
    private val categories = categories.toMutableList()
    private var accountColor = 0
    private var categoryColor = 0
    internal val idsInFile = mutableSetOf<UUID>()
    internal val newAccounts = mutableListOf<AccountEntity>()
    internal val newCategories = mutableListOf<Category>()

    /** An account which the app already has. */
    fun account(id: UUID): AccountEntity? = accounts.firstOrNull { it.id == id }

    /** The account of this name, however it is cased, or a new one. Null without a name. */
    fun account(
        name: String?,
        currency: String?,
        color: Int? = null,
        icon: String? = null,
        orderNum: Double? = null,
    ): AccountEntity? {
        val trimmed = name?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val lower = trimmed.toLowerCaseLocal()
        return accounts.firstOrNull { it.name.toLowerCaseLocal() == lower }
            ?: newAccount(trimmed, currency, color, icon, orderNum)
    }

    private fun newAccount(
        name: String,
        currency: String?,
        color: Int?,
        icon: String?,
        orderNum: Double?,
    ): AccountEntity? {
        val code = currencyOf(currency)
        AssetCode.from(code).getOrNull() ?: return null
        val lower = name.toLowerCaseLocal()
        val account = AccountEntity(
            name = name,
            currency = code,
            color = color ?: when {
                lower.contains("cash") -> Green.toArgb()
                lower.contains("revolut") -> IvyDark.toArgb()
                else -> pickColor(accountColor).also { accountColor = nextColor(accountColor) }
            },
            icon = icon?.let(IconAsset::from)?.getOrNull()?.id,
            orderNum = orderNum ?: accounts.maxOfOrNull { it.orderNum }.nextOrderNum(),
        )
        accounts.add(account)
        newAccounts.add(account)
        return account
    }

    /** The category of this name, however it is cased, or a new one. Null without a name. */
    fun category(
        name: String?,
        color: Int? = null,
        icon: String? = null,
        orderNum: Double? = null,
    ): Category? {
        val trimmed = name?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val lower = trimmed.toLowerCaseLocal()
        return categories.firstOrNull { it.name.value.toLowerCaseLocal() == lower }
            ?: newCategory(trimmed, color, icon, orderNum)
    }

    private fun newCategory(name: String, color: Int?, icon: String?, orderNum: Double?): Category? {
        val argb = color ?: pickColor(categoryColor).also { categoryColor = nextColor(categoryColor) }
        val category = either {
            Category(
                id = CategoryId(UUID.randomUUID()),
                name = NotBlankTrimmedString.from(name).bind(),
                color = ColorInt(argb),
                icon = icon?.let(IconAsset::from)?.getOrNull(),
                orderNum = orderNum ?: categories.maxOfOrNull { it.orderNum }.nextOrderNum(),
            )
        }.getOrNull() ?: return null
        categories.add(category)
        newCategories.add(category)
        return category
    }

    private fun pickColor(index: Int): Int =
        IVY_COLOR_PICKER_COLORS_FREE.getOrElse(index) { IVY_COLOR_PICKER_COLORS_FREE.first() }.toArgb()

    private fun nextColor(index: Int): Int = if (index < IVY_COLOR_PICKER_COLORS_FREE.size) index + 1 else 0

    private fun currencyOf(code: String?): String = try {
        code?.trim()?.takeIf { it.isNotEmpty() }
            ?.let { IvyCurrency.fromCode(it.uppercase())?.code }
            ?: baseCurrency
    } catch (e: IllegalArgumentException) {
        baseCurrency
    }
}

/**
 * The end of both CSV importers: the file is read first, and only then written, all of it in one database transaction.
 * Nothing is written when not more than half of the rows can be read.
 */
class ImportStore @Inject constructor(
    private val settingsDao: SettingsDao,
    private val transactionDao: TransactionDao,
    private val accountDao: AccountDao,
    private val categoryRepository: CategoryRepository,
    private val categoryMapper: CategoryMapper,
    private val accountRepository: AccountRepository,
    private val accountWriter: WriteAccountDao,
    private val categoryWriter: WriteCategoryDao,
    private val transactionWriter: WriteTransactionDao,
    private val databaseTransaction: DatabaseTransaction,
    private val dataObserver: DataObserver,
    private val timeConverter: TimeConverter,
) {
    suspend fun draft(): ImportDraft = ImportDraft(
        accounts = accountDao.findAll(),
        categories = categoryRepository.findAll(),
        baseCurrency = settingsDao.findFirst().currency,
    )

    /** A second row with the same ID is as known as one which the app has. */
    suspend fun isKnown(draft: ImportDraft, id: UUID): Boolean =
        !draft.idsInFile.add(id) || transactionDao.findById(id) != null

    /**
     * [rows] are the rows of the file without its header, [reads] what each of them is.
     * [join] makes one transaction of the two rows of a transfer.
     */
    suspend fun save(
        draft: ImportDraft,
        rows: List<List<String>>,
        reads: List<RowRead>,
        join: (List<Transaction>) -> JoinResult,
        onProgress: suspend (progressPercent: Double) -> Unit,
    ): ImportResult {
        val rowOf = mutableMapOf<UUID, Int>()
        val hasId = mutableSetOf<UUID>()
        val failed = sortedMapOf<Int, String>()
        val duplicates = sortedSetOf<Int>()
        val read = reads.mapIndexedNotNull { row, result ->
            when (result) {
                is RowRead.Read -> result.transaction.also {
                    rowOf[it.id] = row
                    if (result.hasId) hasId.add(it.id)
                }

                is RowRead.Failed -> null.also { failed[row] = result.reason }
                RowRead.Known -> null.also { duplicates.add(row) }
            }
        }
        val joined = join(read)
        val existing = contentOfExisting()
        val fresh = joined.transactions.mapNotNull { transaction ->
            val row = rowOf.getValue(transaction.id)
            val entity = transaction.toSaved()
            val content = entity?.content()
            val count = content?.let { existing[it] } ?: 0
            when {
                entity == null -> null.also { failed[row] = transaction.problem() }
                content != null && transaction.id !in hasId && count > 0 -> null.also {
                    existing[content] = count - 1
                    duplicates.add(row)
                }

                else -> entity
            }
        }
        val isReadable = (rows.size - failed.size) * 2 > rows.size
        val saved = if (isReadable) fresh else emptyList()
        val accountIds = saved.flatMapTo(HashSet()) { listOfNotNull(it.accountId, it.toAccountId) }
        val categoryIds = saved.mapNotNullTo(HashSet()) { it.categoryId }
        val accounts = draft.newAccounts.filter { it.id in accountIds }
        val categories = draft.newCategories.filter { it.id.value in categoryIds }
        write(accounts, categories, saved, onProgress)
        return ImportResult(
            rowsFound = rows.size - joined.mergedCount,
            transactionsImported = saved.size,
            accountsImported = accounts.size,
            categoriesImported = categories.size,
            failedRows = failed.keys.map { csvRow(rows, it) }.toImmutableList(),
            failedReasons = failed.values.toList(),
            duplicateRows = duplicates.size,
            duplicates = duplicates.map { csvRow(rows, it) }.toImmutableList(),
            createdAccounts = accounts.map { it.id },
            createdCategories = categories.map { it.id.value },
            createdTransactions = saved.map { it.id },
        )
    }

    // The header is line 1
    private fun csvRow(rows: List<List<String>>, index: Int): CSVRow = CSVRow(index = index + 2, content = rows[index])

    private suspend fun write(
        accounts: List<AccountEntity>,
        categories: List<Category>,
        transactions: List<TransactionEntity>,
        onProgress: suspend (progressPercent: Double) -> Unit,
    ) {
        if (transactions.isEmpty()) return
        databaseTransaction.run {
            accountWriter.saveMany(accounts)
            categoryWriter.saveMany(with(categoryMapper) { categories.map { it.toEntity() } })
            var written = 0
            transactions.chunked(WriteChunk).forEach { chunk ->
                transactionWriter.saveMany(chunk)
                written += chunk.size
                onProgress(Half + Half * written / transactions.size)
            }
        }
        accountRepository.invalidateMemo()
        categoryRepository.invalidateMemo()
        dataObserver.post(DataWriteEvent.AllDataChange)
    }

    @Suppress("DataClassTypedIDs") // the ids as the table holds them
    private data class Content(
        val account: UUID,
        val toAccount: UUID?,
        val day: LocalDate?,
        val type: TransactionType,
        val amount: Double,
        val title: String,
    )

    private fun TransactionEntity.content(): Content = Content(
        account = accountId,
        toAccount = toAccountId.takeIf { type == TransactionType.TRANSFER },
        day = (dateTime ?: dueDate)?.let { with(timeConverter) { it.toLocalDateTime() } }?.toLocalDate(),
        type = type,
        amount = amount,
        title = title.orEmpty().trim().toLowerCaseLocal(),
    )

    /** How many transactions of each content the app has: one of them stands for one row of the file. */
    private suspend fun contentOfExisting(): MutableMap<Content, Int> =
        transactionDao.findAll().groupingBy { it.content() }.eachCount().toMutableMap()

    private fun Transaction.problem(): String = when {
        type == TransactionType.TRANSFER && (toAccountId == null || toAccountId == accountId) -> FailReason.Account
        dateTime == null && dueDate == null -> FailReason.Date
        else -> FailReason.Amount
    }

    /** The row as version 2.0 saved it, or null when it cannot be saved. */
    private fun Transaction.toSaved(): TransactionEntity? {
        val value = amount.toDouble()
        val time = dateTime ?: dueDate
        val isTransfer = type == TransactionType.TRANSFER
        val isBroken = isTransfer && (toAccountId == null || toAccountId == accountId)
        val isAmount = value.isFinite() && value > 0
        if (isBroken || time == null || !isAmount) return null
        return TransactionEntity(
            accountId = accountId,
            type = type,
            amount = value,
            toAccountId = toAccountId.takeIf { isTransfer },
            toAmount = if (isTransfer) toAmount.toDouble().takeIf { it.isFinite() && it > 0 } ?: value else null,
            title = title?.trim()?.takeIf { it.isNotEmpty() },
            description = description?.trim()?.takeIf { it.isNotEmpty() },
            dateTime = dateTime,
            categoryId = categoryId,
            dueDate = time.takeIf { dateTime == null },
            isSynced = true,
            id = id,
        )
    }

    private companion object {
        const val Half = .5
        const val WriteChunk = 200
    }
}
