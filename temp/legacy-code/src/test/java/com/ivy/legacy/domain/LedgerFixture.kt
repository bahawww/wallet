package com.ivy.legacy.domain

import android.content.Context
import com.ivy.base.TestDispatchersProvider
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.model.TransactionType
import com.ivy.base.time.TimeProvider
import com.ivy.base.time.impl.DeviceTimeProvider
import com.ivy.base.time.impl.StandardTimeConverter
import com.ivy.data.DataObserver
import com.ivy.data.db.dao.fake.FakeAccountDao
import com.ivy.data.db.dao.fake.FakeCategoryDao
import com.ivy.data.db.dao.fake.FakeSettingsDao
import com.ivy.data.db.dao.fake.FakeTransactionDao
import com.ivy.data.db.entity.AccountEntity
import com.ivy.data.db.entity.CategoryEntity
import com.ivy.data.db.entity.TransactionEntity
import com.ivy.data.model.AccountId
import com.ivy.data.model.openingId
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.CurrencyRepository
import com.ivy.data.repository.ExchangeRatesRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.data.repository.fake.fakeRepositoryMemoFactory
import com.ivy.data.repository.mapper.AccountMapper
import com.ivy.data.repository.mapper.CategoryMapper
import com.ivy.data.repository.mapper.TransactionMapper
import com.ivy.domain.money.MoneyContextUseCase
import com.ivy.domain.usecase.account.OpeningBalanceUseCase
import io.mockk.every
import io.mockk.mockk
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.flow.flowOf

/** Real repositories over fake tables, on 23 December 2026 at noon in Jakarta. */
internal class LedgerFixture {
    val zone: ZoneId = ZoneId.of("Asia/Jakarta")
    val today: LocalDate = LocalDate.parse("2026-12-23")
    val bank = AccountEntity(name = "Bank", currency = "USD", color = 0, orderNum = 0.0)
    val savings = AccountEntity(name = "Savings", currency = "USD", color = 0, orderNum = 1.0)

    val accountDao = FakeAccountDao()
    val transactionDao = FakeTransactionDao()
    val categoryDao = FakeCategoryDao()
    private val settingsDao = FakeSettingsDao()
    val dataObserver = DataObserver()

    private val preferences = mutableMapOf<String, Any?>()
    val sharedPrefs = mockk<SharedPrefs> {
        every { getString(any(), any()) } answers { preferences[firstArg()] as String? ?: secondArg() }
        every { getInt(any(), any()) } answers { preferences[firstArg()] as Int? ?: secondArg() }
        every { putString(any(), any()) } answers { preferences[firstArg()] = secondArg<String?>() }
        every { putInt(any(), any()) } answers { preferences[firstArg()] = secondArg<Int>() }
        every { remove(any()) } answers { preferences.remove(firstArg<String>()) }
    }

    val timeProvider = object : TimeProvider by DeviceTimeProvider() {
        override fun getZoneId(): ZoneId = zone
        override fun utcNow(): Instant = local("2026-12-23T12:00")
        override fun localNow(): LocalDateTime = LocalDateTime.parse("2026-12-23T12:00")
        override fun localDateNow(): LocalDate = today
    }
    val timeConverter = StandardTimeConverter(timeProvider)

    val currencyRepository = CurrencyRepository(settingsDao, settingsDao, TestDispatchersProvider)
    val accountRepository = AccountRepository(
        mapper = AccountMapper(currencyRepository),
        accountDao = accountDao,
        writeAccountDao = accountDao,
        dispatchersProvider = TestDispatchersProvider,
        memoFactory = fakeRepositoryMemoFactory(),
    )
    val categoryRepository = CategoryRepository(
        mapper = CategoryMapper(),
        writeCategoryDao = categoryDao,
        categoryDao = categoryDao,
        dispatchersProvider = TestDispatchersProvider,
        memoFactory = fakeRepositoryMemoFactory(),
    )
    val transactionMapper = TransactionMapper(accountRepository)
    val transactionRepository = TransactionRepository(
        mapper = transactionMapper,
        transactionDao = transactionDao,
        writeTransactionDao = transactionDao,
        dispatchersProvider = TestDispatchersProvider,
        tagRepository = mockk(relaxed = true),
    )
    val openingBalance = OpeningBalanceUseCase(
        transactionDao = transactionDao,
        transactionMapper = transactionMapper,
        transactionRepository = transactionRepository,
        dataObserver = dataObserver,
        sharedPrefs = sharedPrefs,
        timeProvider = timeProvider,
        timeConverter = timeConverter,
    )
    val moneyContext = MoneyContextUseCase(
        currencyRepository = currencyRepository,
        exchangeRatesRepository = mockk<ExchangeRatesRepository> {
            every { findAll() } returns flowOf(emptyList())
        },
        categoryRepository = categoryRepository,
        timeProvider = timeProvider,
        timeConverter = timeConverter,
    )
    val context = mockk<Context> {
        every { getString(any()) } returns "Opening balance"
    }

    suspend fun prepare(): LedgerFixture = apply {
        accountDao.saveMany(listOf(bank, savings))
    }

    fun local(dateTime: String): Instant = LocalDateTime.parse(dateTime).atZone(zone).toInstant()

    fun entry(
        amount: Double,
        type: TransactionType = TransactionType.EXPENSE,
        account: AccountEntity = bank,
        to: AccountEntity? = null,
        time: String = "2026-12-20T10:00",
        category: CategoryEntity? = null,
        title: String? = null,
        id: UUID = UUID.randomUUID(),
    ): TransactionEntity = TransactionEntity(
        accountId = account.id,
        type = type,
        amount = amount,
        toAccountId = to?.id,
        toAmount = to?.let { amount },
        dateTime = local(time),
        categoryId = category?.id,
        title = title,
        id = id,
    )

    fun opening(
        amount: Double,
        account: AccountEntity = bank,
        time: String = "2026-12-01T10:00",
    ): TransactionEntity =
        entry(
            amount = amount,
            type = TransactionType.INCOME,
            account = account,
            time = time,
            title = "Opening balance",
            id = openingId(AccountId(account.id)).value,
        )
}
