package com.ivy.importdata.csv

import com.ivy.base.time.impl.TestTimeConverter
import com.ivy.data.db.DatabaseTransaction
import com.ivy.data.db.dao.read.AccountDao
import com.ivy.data.db.dao.read.BudgetDao
import com.ivy.data.db.dao.read.CategoryDao
import com.ivy.data.db.dao.read.LoanDao
import com.ivy.data.db.dao.read.LoanRecordDao
import com.ivy.data.db.dao.read.PlannedPaymentRuleDao
import com.ivy.data.db.dao.read.SavingsGoalDao
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.db.dao.read.TransactionDao
import com.ivy.data.db.dao.read.TransactionTemplateDao
import com.ivy.data.db.dao.write.WriteAccountDao
import com.ivy.data.db.dao.write.WriteCategoryDao
import com.ivy.data.db.dao.write.WriteTransactionDao
import com.ivy.data.db.entity.AccountEntity
import com.ivy.data.db.entity.CategoryEntity
import com.ivy.data.db.entity.TransactionEntity
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.mapper.CategoryMapper
import com.ivy.importdata.csv.domain.CSVImporterV2
import com.ivy.importdata.csv.domain.ImportUndo
import com.ivy.importdata.csv.domain.UndoReads
import com.ivy.legacy.domain.deprecated.logic.csv.CSVImporter
import com.ivy.legacy.domain.deprecated.logic.csv.ImportStore
import com.ivy.wallet.domain.deprecated.logic.csv.CSVMapper
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import java.util.UUID

/** The database of an import in memory. */
internal class FakeDb(accounts: List<AccountEntity> = emptyList()) {
    val accounts = accounts.toMutableList()
    val categories = mutableListOf<CategoryEntity>()
    val transactions = mutableListOf<TransactionEntity>()

    val settingsDao = mockk<SettingsDao> {
        coEvery { findFirst() } returns mockk(relaxed = true) { every { currency } returns "IDR" }
        coEvery { findFirstOrNull() } returns mockk(relaxed = true) { every { currency } returns "IDR" }
    }
    val accountDao = mockk<AccountDao> { coEvery { findAll() } answers { this@FakeDb.accounts.toList() } }
    val categoryDao = mockk<CategoryDao> { coEvery { findAll() } answers { categories.toList() } }
    val transactionDao = mockk<TransactionDao> {
        coEvery { findAll() } answers { transactions.toList() }
        coEvery { findById(any()) } answers { transactions.find { it.id == firstArg() } }
    }
    val ruleDao = mockk<PlannedPaymentRuleDao> { coEvery { findAll() } returns emptyList() }
    val budgetDao = mockk<BudgetDao> { coEvery { findAll() } returns emptyList() }
    val goalDao = mockk<SavingsGoalDao> { coEvery { findAll() } returns emptyList() }
    val loanDao = mockk<LoanDao> { coEvery { findAll() } returns emptyList() }

    private val accountWriter = mockk<WriteAccountDao> {
        coEvery { saveMany(any()) } answers { this@FakeDb.accounts.addAll(firstArg()) }
        coEvery { deleteById(any()) } answers {
            this@FakeDb.accounts.removeAll { it.id == firstArg<UUID>() }
        }
    }
    private val categoryWriter = mockk<WriteCategoryDao> {
        coEvery { saveMany(any()) } answers { categories.addAll(firstArg()) }
        coEvery { deleteById(any()) } answers { categories.removeAll { it.id == firstArg<UUID>() } }
    }
    private val transactionWriter = mockk<WriteTransactionDao> {
        coEvery { saveMany(any()) } answers { transactions.addAll(firstArg()) }
        coEvery { deleteByIds(any()) } answers {
            val ids = firstArg<List<UUID>>().toSet()
            transactions.removeAll { it.id in ids }
        }
    }

    private val store = ImportStore(
        settingsDao = settingsDao,
        transactionDao = transactionDao,
        accountDao = accountDao,
        categoryRepository = mockk<CategoryRepository>(relaxed = true) { coEvery { findAll() } returns emptyList() },
        categoryMapper = CategoryMapper(),
        accountRepository = mockk(relaxed = true),
        accountWriter = accountWriter,
        categoryWriter = categoryWriter,
        transactionWriter = transactionWriter,
        databaseTransaction = DatabaseTransaction { it() },
        dataObserver = mockk(relaxed = true),
        timeConverter = TestTimeConverter(),
    )

    val importer = CSVImporter(store, TestTimeConverter())
    val importerV2 = CSVImporterV2(store, TestTimeConverter(), CSVMapper())

    val undo = ImportUndo(
        reads = UndoReads(
            accountDao = accountDao,
            categoryDao = categoryDao,
            transactionDao = transactionDao,
            ruleDao = ruleDao,
            loanDao = loanDao,
            loanRecordDao = mockk<LoanRecordDao> { coEvery { findAll() } returns emptyList() },
            goalDao = goalDao,
            templateDao = mockk<TransactionTemplateDao> { coEvery { findAll() } returns emptyList() },
            budgetDao = budgetDao,
        ),
        transactionWriter = transactionWriter,
        accountWriter = accountWriter,
        categoryWriter = categoryWriter,
        accountRepository = mockk(relaxed = true),
        categoryRepository = mockk(relaxed = true),
        backupDataUseCase = mockk(relaxed = true),
        databaseTransaction = DatabaseTransaction { it() },
        dataObserver = mockk(relaxed = true),
    )
}
