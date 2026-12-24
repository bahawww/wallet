package com.ivy.legacy.domain

import com.ivy.base.TestDispatchersProvider
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.legacy.Theme
import com.ivy.base.model.TransactionType
import com.ivy.base.time.TimeProvider
import com.ivy.base.time.impl.DeviceTimeProvider
import com.ivy.base.time.impl.StandardTimeConverter
import com.ivy.data.db.dao.fake.FakeAccountDao
import com.ivy.data.db.dao.fake.FakeBudgetDao
import com.ivy.data.db.dao.fake.FakeSettingsDao
import com.ivy.data.db.dao.fake.FakeTransactionDao
import com.ivy.data.db.dao.read.ExchangeRatesDao
import com.ivy.data.db.entity.AccountEntity
import com.ivy.data.db.entity.BudgetEntity
import com.ivy.data.db.entity.ExchangeRateEntity
import com.ivy.data.db.entity.SettingsEntity
import com.ivy.data.db.entity.TransactionEntity
import com.ivy.data.model.IntervalType
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CurrencyRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.data.repository.fake.fakeRepositoryMemoFactory
import com.ivy.data.repository.mapper.AccountMapper
import com.ivy.data.repository.mapper.TransactionMapper
import com.ivy.legacy.domain.action.budget.CurrentBudgetsAct
import com.ivy.wallet.domain.action.account.AccountsAct
import com.ivy.wallet.domain.action.budget.BudgetsAct
import com.ivy.wallet.domain.action.settings.BaseCurrencyAct
import com.ivy.wallet.domain.action.transaction.HistoryTrnsAct
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.spyk
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale
import java.util.UUID

/** The real calculation of the budgets over fake tables. */
internal class BudgetsFixture(
    var today: String,
    var zone: String = "UTC",
    var locale: Locale = Locale.UK,
    var startDayOfMonth: Int = 1,
) {
    val bank = AccountEntity(name = "Bank", currency = "USD", color = 0)
    val savings = AccountEntity(name = "Savings", currency = "USD", color = 0)
    val euro = AccountEntity(name = "Euro", currency = "EUR", color = 0)

    val budgetDao = FakeBudgetDao()
    val transactionDao = spyk(FakeTransactionDao())
    val exchangeRatesDao = mockk<ExchangeRatesDao> {
        coEvery { findByBaseCurrencyAndCurrency("USD", "EUR") } returns
            ExchangeRateEntity(baseCurrency = "USD", currency = "EUR", rate = 0.5)
    }
    private val accountDao = FakeAccountDao()
    private val settingsDao = FakeSettingsDao()
    private val timeProvider = object : TimeProvider by DeviceTimeProvider() {
        override fun getZoneId(): ZoneId = ZoneId.of(zone)
        override fun localDateNow(): LocalDate = LocalDate.parse(today)
    }

    val currentBudgets = CurrentBudgetsAct(
        sharedPrefs = mockk<SharedPrefs> {
            every { getInt(SharedPrefs.START_DATE_OF_MONTH, 1) } answers { startDayOfMonth }
        },
        accountsAct = AccountsAct(accountDao),
        baseCurrencyAct = BaseCurrencyAct(settingsDao),
        budgetsAct = BudgetsAct(budgetDao),
        historyTrnsAct = HistoryTrnsAct(transactionRepository()),
        exchangeRatesDao = exchangeRatesDao,
        timeProvider = timeProvider,
        timeConverter = StandardTimeConverter(timeProvider),
        devicePreferences = mockk { every { locale() } answers { locale } },
    )

    suspend fun prepare(): BudgetsFixture = apply {
        accountDao.saveMany(listOf(bank, savings, euro))
        settingsDao.save(
            SettingsEntity(Theme.LIGHT, currency = "USD", bufferAmount = 0.0, name = "Me")
        )
    }

    suspend fun spend(
        time: String,
        amount: Double,
        category: UUID? = null,
        account: AccountEntity = bank,
        type: TransactionType = TransactionType.EXPENSE,
    ): Unit = transactionDao.save(
        TransactionEntity(
            accountId = account.id,
            type = type,
            amount = amount,
            toAccountId = savings.id.takeIf { type == TransactionType.TRANSFER },
            categoryId = category,
            dateTime = LocalDateTime.parse(time).atZone(ZoneId.of(zone)).toInstant(),
        )
    )

    private fun transactionRepository(): TransactionRepository = TransactionRepository(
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
}

internal fun budgetEntity(
    amount: Double = 100.0,
    period: IntervalType = IntervalType.MONTH,
    since: String? = null,
    base: Double = 0.0,
    categories: List<UUID> = emptyList(),
    name: String = "Food",
): BudgetEntity = BudgetEntity(
    name = name,
    amount = amount,
    categoryIdsSerialized = categories.joinToString(",").ifEmpty { null },
    accountIdsSerialized = null,
    orderId = 0.0,
    period = period,
    rolloverSince = since?.let { LocalDate.parse(it).toEpochDay() },
    rolloverBase = base,
)
