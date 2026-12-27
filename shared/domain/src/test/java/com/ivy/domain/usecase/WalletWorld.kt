package com.ivy.domain.usecase

import com.ivy.base.TestDispatchersProvider
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.model.TransactionType
import com.ivy.base.time.TimeConverter
import com.ivy.base.time.TimeProvider
import com.ivy.data.DataObserver
import com.ivy.data.db.DatabaseTransaction
import com.ivy.data.db.dao.fake.FakeAccountDao
import com.ivy.data.db.dao.fake.FakeLoanDao
import com.ivy.data.db.dao.fake.FakeLoanRecordDao
import com.ivy.data.db.dao.fake.FakePlannedPaymentDao
import com.ivy.data.db.dao.fake.FakeSavingsGoalDao
import com.ivy.data.db.dao.fake.FakeTransactionDao
import com.ivy.data.db.dao.fake.FakeTransactionTemplateDao
import com.ivy.data.db.dao.write.WriteAccountDao
import com.ivy.data.db.dao.write.WriteLoanDao
import com.ivy.data.db.dao.write.WriteLoanRecordDao
import com.ivy.data.db.dao.write.WritePlannedPaymentRuleDao
import com.ivy.data.db.dao.write.WriteSavingsGoalDao
import com.ivy.data.db.dao.write.WriteTransactionDao
import com.ivy.data.db.dao.write.WriteTransactionTemplateDao
import com.ivy.data.db.entity.AccountEntity
import com.ivy.data.db.entity.LoanEntity
import com.ivy.data.db.entity.LoanRecordEntity
import com.ivy.data.db.entity.PlannedPaymentRuleEntity
import com.ivy.data.db.entity.SavingsGoalEntity
import com.ivy.data.db.entity.TransactionEntity
import com.ivy.data.db.entity.TransactionTemplateEntity
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CurrencyRepository
import com.ivy.data.repository.RepositoryMemoFactory
import com.ivy.data.repository.TransactionRepository
import com.ivy.data.repository.mapper.AccountMapper
import com.ivy.data.repository.mapper.TransactionMapper
import com.ivy.domain.money.effectOn
import com.ivy.domain.usecase.account.ChangeAccountCurrencyUseCase
import com.ivy.domain.usecase.account.OpeningBalanceUseCase
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import java.io.IOException
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import java.util.UUID

internal val now: Instant = Instant.parse("2026-12-24T03:00:00Z")
internal val today: LocalDate = LocalDate.parse("2026-12-24")

internal object UtcTime : TimeConverter {
    override fun Instant.toLocalDateTime(): LocalDateTime = atZone(ZoneOffset.UTC).toLocalDateTime()
    override fun Instant.toLocalDate(): LocalDate = toLocalDateTime().toLocalDate()
    override fun Instant.toLocalTime(): LocalTime = toLocalDateTime().toLocalTime()
    override fun LocalDateTime.toUTC(): Instant = toInstant(ZoneOffset.UTC)
}

internal fun timeProvider(): TimeProvider = mockk {
    every { utcNow() } returns now
    every { localDateNow() } returns today
}

/** SharedPrefs on a map. */
internal fun prefs(map: MutableMap<String, Any?> = mutableMapOf()): SharedPrefs = mockk {
    every { has(any()) } answers { firstArg<String>() in map }
    every { getBoolean(any(), any()) } answers { map[firstArg()] as Boolean? ?: secondArg() }
    every { getInt(any(), any()) } answers { map[firstArg()] as Int? ?: secondArg() }
    every { getLong(any(), any()) } answers { map[firstArg()] as Long? ?: secondArg() }
    every { getString(any(), any()) } answers { map[firstArg()] as String? ?: secondArg<String?>() }
    every { putBoolean(any(), any()) } answers { map[firstArg()] = secondArg<Boolean>() }
    every { putInt(any(), any()) } answers { map[firstArg()] = secondArg<Int>() }
    every { putLong(any(), any()) } answers { map[firstArg()] = secondArg<Long>() }
    every { putString(any(), any()) } answers { map[firstArg()] = secondArg<String?>() }
}

internal fun account(name: String, currency: String, orderNum: Double = 0.0): Account = Account(
    id = AccountId(UUID.randomUUID()),
    name = NotBlankTrimmedString.unsafe(name),
    asset = AssetCode.unsafe(currency),
    color = ColorInt(1),
    icon = null,
    includeInBalance = true,
    orderNum = orderNum,
)

internal data class Snapshot(
    val accounts: Set<AccountEntity>,
    val transactions: Set<TransactionEntity>,
    val rules: Set<PlannedPaymentRuleEntity>,
    val templates: Set<TransactionTemplateEntity>,
    val goals: Set<SavingsGoalEntity>,
    val loans: Set<LoanEntity>,
    val records: Set<LoanRecordEntity>,
)

/**
 * The database in memory. The write with the number [failAt] fails, and a database transaction that
 * fails puts everything back as it was, like the one of Room.
 */
@Suppress("TooManyFunctions")
internal class WalletWorld(val base: String = "IDR") {
    val accountDao = FakeAccountDao()
    val transactionDao = FakeTransactionDao()
    val ruleDao = FakePlannedPaymentDao()
    val templateDao = FakeTransactionTemplateDao()
    val goalDao = FakeSavingsGoalDao()
    val loanDao = FakeLoanDao()
    val loanRecordDao = FakeLoanRecordDao()
    val preferences = mutableMapOf<String, Any?>()
    val observer = DataObserver()

    var writes = 0
        private set
    var failAt = 0
        set(value) {
            field = value
            writes = 0
        }

    private suspend fun write(block: suspend () -> Unit) {
        writes++
        if (writes == failAt) throw IOException("The disk is full")
        block()
    }

    private val currencyRepository = mockk<CurrencyRepository> {
        coEvery { getBaseCurrency() } returns AssetCode.unsafe(base)
    }
    private val accountMapper = AccountMapper(currencyRepository)

    val transactionWriter = object : WriteTransactionDao by transactionDao {
        override suspend fun save(value: TransactionEntity): Unit =
            write { transactionDao.save(value) }
        override suspend fun saveMany(value: List<TransactionEntity>): Unit =
            write { transactionDao.saveMany(value) }

        override suspend fun deleteByIds(ids: List<UUID>): Unit =
            write { transactionDao.deleteByIds(ids) }
    }
    private val accountWriter = object : WriteAccountDao by accountDao {
        override suspend fun save(value: AccountEntity): Unit =
            write { accountDao.save(value) }
    }
    private val ruleWriter = object : WritePlannedPaymentRuleDao by ruleDao {
        override suspend fun saveMany(value: List<PlannedPaymentRuleEntity>): Unit =
            write { ruleDao.saveMany(value) }
    }
    private val templateWriter = object : WriteTransactionTemplateDao by templateDao {
        override suspend fun saveMany(value: List<TransactionTemplateEntity>): Unit =
            write { templateDao.saveMany(value) }
    }
    private val goalWriter = object : WriteSavingsGoalDao by goalDao {
        override suspend fun saveMany(value: List<SavingsGoalEntity>): Unit =
            write { goalDao.saveMany(value) }
    }
    private val loanWriter = object : WriteLoanDao by loanDao {
        override suspend fun saveMany(value: List<LoanEntity>): Unit =
            write { loanDao.saveMany(value) }
    }
    private val loanRecordWriter = object : WriteLoanRecordDao by loanRecordDao {
        override suspend fun saveMany(value: List<LoanRecordEntity>): Unit =
            write { loanRecordDao.saveMany(value) }
    }

    val accountRepository = AccountRepository(
        mapper = accountMapper,
        accountDao = accountDao,
        writeAccountDao = accountDao,
        dispatchersProvider = TestDispatchersProvider,
        memoFactory = RepositoryMemoFactory(DataObserver(), TestDispatchersProvider),
    )
    private val mapper = TransactionMapper(accountRepository)
    val transactions = TransactionRepository(
        mapper = mapper,
        transactionDao = transactionDao,
        writeTransactionDao = transactionWriter,
        dispatchersProvider = TestDispatchersProvider,
        tagRepository = mockk(relaxed = true),
    )

    val openingBalance = OpeningBalanceUseCase(
        transactionDao = transactionDao,
        transactionMapper = mapper,
        transactionRepository = transactions,
        dataObserver = observer,
        sharedPrefs = prefs(preferences),
        timeProvider = timeProvider(),
        timeConverter = UtcTime,
    )

    private val databaseTransaction = DatabaseTransaction { block ->
        val before = snapshot()
        try {
            block()
        } catch (e: IOException) {
            restore(before)
            throw e
        }
    }

    val changeCurrency = ChangeAccountCurrencyUseCase(
        databaseTransaction = databaseTransaction,
        accountDao = accountDao,
        accountWriter = accountWriter,
        accountRepository = accountRepository,
        currencyRepository = currencyRepository,
        transactionDao = transactionDao,
        transactionWriter = transactionWriter,
        ruleDao = ruleDao,
        ruleWriter = ruleWriter,
        templateDao = templateDao,
        templateWriter = templateWriter,
        goalDao = goalDao,
        goalWriter = goalWriter,
        loanDao = loanDao,
        loanWriter = loanWriter,
        loanRecordDao = loanRecordDao,
        loanRecordWriter = loanRecordWriter,
        openingBalance = openingBalance,
        dataObserver = observer,
    )

    suspend fun add(vararg accounts: Account) {
        accounts.forEach { accountDao.save(with(accountMapper) { it.toEntity() }) }
    }

    suspend fun entry(
        account: Account,
        amount: Double,
        type: TransactionType = TransactionType.EXPENSE,
        to: Account? = null,
        toAmount: Double? = null,
        time: Instant = now,
    ): TransactionEntity = TransactionEntity(
        accountId = account.id.value,
        type = type,
        amount = amount,
        toAccountId = to?.id?.value,
        toAmount = toAmount,
        dateTime = time,
    ).also { transactionDao.save(it) }

    /** In the currency of the account. */
    suspend fun balance(account: Account): BigDecimal {
        val ids = setOf(account.id.value)
        return transactions.findAllWithOpening()
            .filter { it.settled }
            .sumOf { transaction -> transaction.effectOn(ids) { it.amount.value.toBigDecimal() } }
    }

    suspend fun snapshot(): Snapshot = Snapshot(
        accounts = accountDao.findAll(false).toSet(),
        transactions = transactionDao.findAll().toSet(),
        rules = (ruleDao.findAll() + ruleDao.findStopped()).toSet(),
        templates = templateDao.findAll().toSet(),
        goals = goalDao.findAll().toSet(),
        loans = loanDao.findAll().toSet(),
        records = loanRecordDao.findAll().toSet(),
    )

    private suspend fun restore(snapshot: Snapshot) {
        accountDao.deleteAll()
        accountDao.saveMany(snapshot.accounts.toList())
        transactionDao.deleteAll()
        transactionDao.saveMany(snapshot.transactions.toList())
        ruleDao.deleteAll()
        ruleDao.saveMany(snapshot.rules.toList())
        templateDao.deleteAll()
        templateDao.saveMany(snapshot.templates.toList())
        goalDao.deleteAll()
        goalDao.saveMany(snapshot.goals.toList())
        loanDao.deleteAll()
        loanDao.saveMany(snapshot.loans.toList())
        loanRecordDao.deleteAll()
        loanRecordDao.saveMany(snapshot.records.toList())
    }
}
