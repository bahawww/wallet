package com.ivy.legacy.domain

import com.ivy.base.TestDispatchersProvider
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.legacy.Theme
import com.ivy.base.model.TransactionType
import com.ivy.base.time.TimeProvider
import com.ivy.base.time.impl.TestTimeConverter
import com.ivy.data.db.dao.fake.FakeAccountDao
import com.ivy.data.db.dao.fake.FakeBudgetDao
import com.ivy.data.db.dao.fake.FakeSettingsDao
import com.ivy.data.db.dao.fake.FakeTransactionDao
import com.ivy.data.db.entity.AccountEntity
import com.ivy.data.db.entity.BudgetEntity
import com.ivy.data.db.entity.SettingsEntity
import com.ivy.data.db.entity.TransactionEntity
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CurrencyRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.data.repository.fake.fakeRepositoryMemoFactory
import com.ivy.data.repository.mapper.AccountMapper
import com.ivy.data.repository.mapper.TransactionMapper
import com.ivy.legacy.domain.action.budget.BudgetLevel
import com.ivy.legacy.domain.action.budget.CurrentBudgetsAct
import com.ivy.legacy.domain.action.budget.budgetLevel
import com.ivy.wallet.domain.action.account.AccountsAct
import com.ivy.wallet.domain.action.budget.BudgetsAct
import com.ivy.wallet.domain.action.exchange.ExchangeAct
import com.ivy.wallet.domain.action.settings.BaseCurrencyAct
import com.ivy.wallet.domain.action.transaction.HistoryTrnsAct
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

class CurrentBudgetsTest {
    @Test
    fun `the level starts at 80 percent and is exceeded above the limit`() {
        budgetLevel(spent = 79.99, limit = 100.0) shouldBe null
        budgetLevel(spent = 80.0, limit = 100.0) shouldBe BudgetLevel.NEAR
        budgetLevel(spent = 2.4, limit = 3.0) shouldBe BudgetLevel.NEAR
        budgetLevel(spent = 100.0, limit = 100.0) shouldBe BudgetLevel.NEAR
        budgetLevel(spent = 100.01, limit = 100.0) shouldBe BudgetLevel.EXCEEDED
        budgetLevel(spent = 0.0, limit = 0.0) shouldBe null
    }

    @Test
    fun `only expenses of the budget count`() = runTest {
        val account = AccountEntity(name = "Bank", currency = "USD", color = 0)
        val savings = AccountEntity(name = "Savings", currency = "USD", color = 0)
        val food = UUID.randomUUID()
        val transport = UUID.randomUUID()
        val accountDao = FakeAccountDao().apply { saveMany(listOf(account, savings)) }
        val settingsDao = FakeSettingsDao().apply {
            save(SettingsEntity(Theme.LIGHT, currency = "USD", bufferAmount = 0.0, name = "Me"))
        }
        val budgetDao = FakeBudgetDao().apply {
            save(
                BudgetEntity(
                    name = "Food",
                    amount = 100.0,
                    categoryIdsSerialized = food.toString(),
                    accountIdsSerialized = null,
                    orderId = 0.0,
                )
            )
        }
        val transactionDao = FakeTransactionDao()
        fun trn(type: TransactionType, amount: Double, category: UUID?) = TransactionEntity(
            accountId = account.id,
            type = type,
            amount = amount,
            toAccountId = savings.id.takeIf { type == TransactionType.TRANSFER },
            categoryId = category,
            dateTime = Instant.now(),
        )
        transactionDao.saveMany(
            listOf(
                trn(TransactionType.EXPENSE, 1.1, food),
                trn(TransactionType.EXPENSE, 1.1, food),
                trn(TransactionType.EXPENSE, 1.1, food),
                trn(TransactionType.EXPENSE, 50.0, transport),
                trn(TransactionType.INCOME, 20.0, food),
                trn(TransactionType.TRANSFER, 30.0, food),
                // Planned, not paid yet
                trn(TransactionType.EXPENSE, 40.0, food).copy(dateTime = null, dueDate = Instant.now()),
            )
        )
        val repository = TransactionRepository(
            mapper = TransactionMapper(
                AccountRepository(
                    mapper = AccountMapper(
                        CurrencyRepository(settingsDao, settingsDao, TestDispatchersProvider)
                    ),
                    accountDao = accountDao,
                    writeAccountDao = accountDao,
                    dispatchersProvider = TestDispatchersProvider,
                    memoFactory = fakeRepositoryMemoFactory(),
                )
            ),
            transactionDao = transactionDao,
            writeTransactionDao = transactionDao,
            dispatchersProvider = TestDispatchersProvider,
            tagRepository = mockk(relaxed = true),
        )
        val currentBudgets = CurrentBudgetsAct(
            sharedPrefs = mockk<SharedPrefs> {
                every { getInt(SharedPrefs.START_DATE_OF_MONTH, 1) } returns 1
            },
            accountsAct = AccountsAct(accountDao),
            baseCurrencyAct = BaseCurrencyAct(settingsDao),
            budgetsAct = BudgetsAct(budgetDao),
            historyTrnsAct = HistoryTrnsAct(repository),
            exchangeAct = ExchangeAct(mockk()),
            timeProvider = mockk<TimeProvider> {
                every { getZoneId() } returns ZoneId.of("UTC")
                every { utcNow() } returns Instant.now()
            },
            timeConverter = TestTimeConverter(),
        )

        currentBudgets().budgets.single().spent shouldBe 3.3
    }
}
