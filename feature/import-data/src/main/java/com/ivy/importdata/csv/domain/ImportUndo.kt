package com.ivy.importdata.csv.domain

import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.backup.BackupDataUseCase
import com.ivy.data.backup.ImportResult
import com.ivy.data.backup.RestoreUndo
import com.ivy.data.db.DatabaseTransaction
import com.ivy.data.db.dao.read.AccountDao
import com.ivy.data.db.dao.read.BudgetDao
import com.ivy.data.db.dao.read.CategoryDao
import com.ivy.data.db.dao.read.LoanDao
import com.ivy.data.db.dao.read.LoanRecordDao
import com.ivy.data.db.dao.read.PlannedPaymentRuleDao
import com.ivy.data.db.dao.read.SavingsGoalDao
import com.ivy.data.db.dao.read.TransactionDao
import com.ivy.data.db.dao.read.TransactionTemplateDao
import com.ivy.data.db.dao.write.WriteAccountDao
import com.ivy.data.db.dao.write.WriteCategoryDao
import com.ivy.data.db.dao.write.WriteTransactionDao
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CategoryRepository
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** One import or restore which can still be taken back. */
sealed interface UndoEntry {
    /** The number of transactions which the undo deletes. */
    val count: Int

    data class Csv(
        val transactions: List<UUID>,
        val accounts: List<UUID>,
        val categories: List<UUID>,
    ) : UndoEntry {
        override val count: Int get() = transactions.size
    }

    data class Backup(val undo: RestoreUndo) : UndoEntry {
        override val count: Int get() = undo.addedTransactions
    }
}

/** Where the data of the app is read to see what an undo may delete. */
class UndoReads @Inject constructor(
    private val accountDao: AccountDao,
    private val categoryDao: CategoryDao,
    private val transactionDao: TransactionDao,
    private val ruleDao: PlannedPaymentRuleDao,
    private val loanDao: LoanDao,
    private val loanRecordDao: LoanRecordDao,
    private val goalDao: SavingsGoalDao,
    private val templateDao: TransactionTemplateDao,
    private val budgetDao: BudgetDao,
) {
    /** Every ID which the app has, as text: transactions, accounts and categories. */
    suspend fun ids(): Set<String> = buildSet {
        transactionDao.findAll().forEach { add(it.id.toString()) }
        accountDao.findAll().forEach { add(it.id.toString()) }
        categoryDao.findAll().forEach { add(it.id.toString()) }
    }

    suspend fun usedAccounts(): Set<UUID> = buildSet {
        transactionDao.findAll().forEach {
            add(it.accountId)
            it.toAccountId?.let(::add)
        }
        ruleDao.findAll().forEach { add(it.accountId) }
        loanDao.findAll().forEach { it.accountId?.let(::add) }
        loanRecordDao.findAll().forEach { it.accountId?.let(::add) }
        goalDao.findAll().forEach { add(it.accountId) }
        templateDao.findAll().forEach {
            add(it.accountId)
            it.toAccountId?.let(::add)
        }
        val budgets = budgetDao.findAll().mapNotNull { it.accountIdsSerialized }
        accountDao.findAll().filter { account -> budgets.any { account.id.toString() in it } }.forEach { add(it.id) }
    }

    suspend fun usedCategories(): Set<UUID> = buildSet {
        transactionDao.findAll().forEach { it.categoryId?.let(::add) }
        ruleDao.findAll().forEach { it.categoryId?.let(::add) }
        templateDao.findAll().forEach { it.categoryId?.let(::add) }
        val budgets = budgetDao.findAll().mapNotNull { it.categoryIdsSerialized }
        categoryDao.findAll().filter { category -> budgets.any { category.id.toString() in it } }.forEach { add(it.id) }
    }
}

/** The imports of this run of the app, the last one first. It lives in memory only. */
@Singleton
class ImportUndo @Inject constructor(
    private val reads: UndoReads,
    private val transactionWriter: WriteTransactionDao,
    private val accountWriter: WriteAccountDao,
    private val categoryWriter: WriteCategoryDao,
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val backupDataUseCase: BackupDataUseCase,
    private val databaseTransaction: DatabaseTransaction,
    private val dataObserver: DataObserver,
) {
    private val entries = ArrayDeque<UndoEntry>()

    fun push(result: ImportResult) {
        if (result.createdTransactions.isEmpty()) return
        entries.addLast(
            UndoEntry.Csv(result.createdTransactions, result.createdAccounts, result.createdCategories)
        )
    }

    fun push(undo: RestoreUndo) {
        entries.addLast(UndoEntry.Backup(undo))
    }

    /** What an undo takes back now. Entries of which nothing is left, as after "delete all data", are dropped. */
    suspend fun last(): UndoEntry? {
        if (entries.isEmpty()) return null
        val ids = reads.ids()
        entries.removeAll { entry -> entry.ids().none { it in ids } }
        return entries.lastOrNull()
    }

    suspend fun undoLast() {
        when (val entry = entries.lastOrNull()) {
            is UndoEntry.Csv -> delete(entry)
            is UndoEntry.Backup -> backupDataUseCase.undoRestore(entry.undo)
            null -> return
        }
        entries.removeLast()
    }

    private fun UndoEntry.ids(): List<String> = when (this) {
        is UndoEntry.Csv -> (transactions + accounts + categories).map { it.toString() }
        is UndoEntry.Backup -> undo.restoredIds.values.flatten()
    }

    private suspend fun delete(entry: UndoEntry.Csv) {
        databaseTransaction.run {
            entry.transactions.chunked(DeleteChunk).forEach { transactionWriter.deleteByIds(it) }
            // What the import created stays when other data uses it by now
            val accounts = reads.usedAccounts()
            entry.accounts.filterNot { it in accounts }.forEach { accountWriter.deleteById(it) }
            val categories = reads.usedCategories()
            entry.categories.filterNot { it in categories }.forEach { categoryWriter.deleteById(it) }
        }
        accountRepository.invalidateMemo()
        categoryRepository.invalidateMemo()
        dataObserver.post(DataWriteEvent.AllDataChange)
    }

    private companion object {
        // SQLite takes at most 999 parameters
        const val DeleteChunk = 500
    }
}
