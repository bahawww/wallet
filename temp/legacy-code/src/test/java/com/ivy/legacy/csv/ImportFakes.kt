package com.ivy.legacy.csv

import com.ivy.base.time.impl.TestTimeConverter
import com.ivy.data.db.DatabaseTransaction
import com.ivy.data.db.dao.read.AccountDao
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.db.dao.read.TransactionDao
import com.ivy.data.db.dao.write.WriteAccountDao
import com.ivy.data.db.dao.write.WriteCategoryDao
import com.ivy.data.db.dao.write.WriteTransactionDao
import com.ivy.data.db.entity.AccountEntity
import com.ivy.data.db.entity.CategoryEntity
import com.ivy.data.db.entity.TransactionEntity
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.mapper.CategoryMapper
import com.ivy.legacy.domain.deprecated.logic.csv.CSVImporter
import com.ivy.legacy.domain.deprecated.logic.csv.ImportStore
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk

/** The database of an import in memory. */
internal class ImportFakes(accounts: List<AccountEntity> = emptyList()) {
    val accounts = accounts.toMutableList()
    val categories = mutableListOf<CategoryEntity>()
    val transactions = mutableListOf<TransactionEntity>()
    val transactionDao = mockk<TransactionDao> {
        coEvery { findAll() } answers { transactions.toList() }
        coEvery { findById(any()) } answers { transactions.find { it.id == firstArg() } }
    }

    val store = ImportStore(
        settingsDao = mockk<SettingsDao> {
            coEvery { findFirst() } returns mockk(relaxed = true) { every { currency } returns "IDR" }
        },
        transactionDao = transactionDao,
        accountDao = mockk<AccountDao> { coEvery { findAll() } answers { this@ImportFakes.accounts.toList() } },
        categoryRepository = mockk<CategoryRepository>(relaxed = true) { coEvery { findAll() } returns emptyList() },
        categoryMapper = CategoryMapper(),
        accountRepository = mockk(relaxed = true),
        accountWriter = mockk<WriteAccountDao> {
            coEvery { saveMany(any()) } answers { this@ImportFakes.accounts.addAll(firstArg()) }
        },
        categoryWriter = mockk<WriteCategoryDao> {
            coEvery { saveMany(any()) } answers { categories.addAll(firstArg()) }
        },
        transactionWriter = mockk<WriteTransactionDao> {
            coEvery { saveMany(any()) } answers { transactions.addAll(firstArg()) }
        },
        databaseTransaction = DatabaseTransaction { it() },
        dataObserver = mockk(relaxed = true),
        timeConverter = TestTimeConverter(),
    )

    val importer = CSVImporter(store, TestTimeConverter())

    fun accountName(id: java.util.UUID): String = accounts.first { it.id == id }.name

    fun categoryName(id: java.util.UUID): String = categories.first { it.id == id }.name
}
