package com.ivy.domain.usecase

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.model.TransactionType
import com.ivy.base.threading.IvyDispatchersProvider
import com.ivy.base.time.TimeConverter
import com.ivy.base.time.TimeProvider
import com.ivy.data.DataObserver
import com.ivy.data.db.IvyRoomDatabase
import com.ivy.data.db.dao.write.WriteAccountDao
import com.ivy.data.db.entity.AccountEntity
import com.ivy.data.db.entity.SavingsGoalEntity
import com.ivy.data.db.entity.TransactionEntity
import com.ivy.data.di.RoomDbModule
import com.ivy.data.model.Account
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CurrencyRepository
import com.ivy.data.repository.RepositoryMemoFactory
import com.ivy.data.repository.TransactionRepository
import com.ivy.data.repository.mapper.AccountMapper
import com.ivy.data.repository.mapper.TransactionMapper
import com.ivy.domain.usecase.account.ChangeAccountCurrencyUseCase
import com.ivy.domain.usecase.account.OpeningBalanceUseCase
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import java.util.UUID

/** What the unit tests cannot show: the real transaction of Room neither hangs nor saves a part. */
@RunWith(AndroidJUnit4::class)
class ChangeAccountCurrencyRoomTest {
    private lateinit var db: IvyRoomDatabase
    private val accountId = UUID.randomUUID()
    private val account = AccountEntity(name = "Wise", currency = "USD", color = 1, id = accountId)
    private val row = TransactionEntity(
        accountId = accountId,
        type = TransactionType.EXPENSE,
        amount = 10.0,
        dateTime = Instant.parse("2026-12-24T03:00:00Z"),
    )
    private val goal = SavingsGoalEntity("Laptop", 500.0, accountId = accountId, saved = 50.0)

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, IvyRoomDatabase::class.java).build()
        runBlocking {
            db.writeAccountDao.save(account)
            db.writeTransactionDao.save(row)
            db.writeSavingsGoalDao.save(goal)
        }
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun convertsInOneTransaction() = runBlocking<Unit> {
        change(db.writeAccountDao)

        db.transactionDao.findById(row.id)?.amount shouldBe 160_000.0
        db.savingsGoalDao.findAll().single().saved shouldBe 800_000.0
        db.accountDao.findById(accountId)?.currency shouldBe "IDR"
        // The opening balance that makes the balance what was asked for
        db.transactionDao.findAll().sumOf {
            if (it.type == TransactionType.INCOME) it.amount else -it.amount
        } shouldBe 1_000.0
    }

    @Test
    fun aFailureAtTheLastWriteSavesNothing() = runBlocking<Unit> {
        val failing = object : WriteAccountDao by db.writeAccountDao {
            override suspend fun save(value: AccountEntity) = throw IOException("The disk is full")
        }

        runCatching { change(failing) }.exceptionOrNull()?.message shouldBe "The disk is full"

        db.transactionDao.findAll() shouldBe listOf(row)
        db.savingsGoalDao.findAll() shouldBe listOf(goal)
        db.accountDao.findById(accountId)?.currency shouldBe "USD"
    }

    private suspend fun change(accountWriter: WriteAccountDao) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dispatchers = IvyDispatchersProvider()
        val currencyRepository =
            CurrencyRepository(db.settingsDao, db.writeSettingsDao, dispatchers)
        val accountMapper = AccountMapper(currencyRepository)
        val accountRepository = AccountRepository(
            mapper = accountMapper,
            accountDao = db.accountDao,
            writeAccountDao = db.writeAccountDao,
            dispatchersProvider = dispatchers,
            memoFactory = RepositoryMemoFactory(DataObserver(), dispatchers),
        )
        val mapper = TransactionMapper(accountRepository)
        val openingBalance = OpeningBalanceUseCase(
            transactionDao = db.transactionDao,
            transactionMapper = mapper,
            transactionRepository = TransactionRepository(
                mapper = mapper,
                transactionDao = db.transactionDao,
                writeTransactionDao = db.writeTransactionDao,
                dispatchersProvider = dispatchers,
                tagRepository = mockk(),
            ),
            dataObserver = DataObserver(),
            sharedPrefs = SharedPrefs(context),
            timeProvider = mockk<TimeProvider> {
                every { utcNow() } returns row.dateTime!!
                every { localDateNow() } returns LocalDate.parse("2026-12-24")
            },
            timeConverter = utc,
        )
        val useCase = ChangeAccountCurrencyUseCase(
            databaseTransaction = RoomDbModule.provideDatabaseTransaction(db),
            accountDao = db.accountDao,
            accountWriter = accountWriter,
            accountRepository = accountRepository,
            currencyRepository = currencyRepository,
            transactionDao = db.transactionDao,
            transactionWriter = db.writeTransactionDao,
            ruleDao = db.plannedPaymentRuleDao,
            ruleWriter = db.writePlannedPaymentRuleDao,
            templateDao = db.transactionTemplateDao,
            templateWriter = db.writeTransactionTemplateDao,
            goalDao = db.savingsGoalDao,
            goalWriter = db.writeSavingsGoalDao,
            loanDao = db.loanDao,
            loanWriter = db.writeLoanDao,
            loanRecordDao = db.loanRecordDao,
            loanRecordWriter = db.writeLoanRecordDao,
            openingBalance = openingBalance,
            dataObserver = DataObserver(),
        )
        val stored: Account = with(accountMapper) { account.toDomain() }.getOrNull()!!
        withTimeout(TimeoutMillis) {
            useCase(
                account = stored,
                new = AssetCode.unsafe("IDR"),
                rate = BigDecimal(16_000),
                balance = BigDecimal(1_000),
                title = NotBlankTrimmedString.unsafe("Saldo awal"),
            )
        }
    }

    private val utc = object : TimeConverter {
        override fun Instant.toLocalDateTime(): LocalDateTime =
            atZone(ZoneOffset.UTC).toLocalDateTime()

        override fun Instant.toLocalDate(): LocalDate = toLocalDateTime().toLocalDate()
        override fun Instant.toLocalTime(): LocalTime = toLocalDateTime().toLocalTime()
        override fun LocalDateTime.toUTC(): Instant = toInstant(ZoneOffset.UTC)
    }

    private companion object {
        const val TimeoutMillis = 60_000L
    }
}
