package com.ivy.legacy.domain

import androidx.compose.ui.graphics.Color
import com.ivy.base.legacy.Theme
import com.ivy.base.model.TransactionType
import com.ivy.base.time.TimeProvider
import com.ivy.base.time.impl.StandardTimeConverter
import com.ivy.data.db.dao.fake.FakeAccountDao
import com.ivy.data.db.dao.fake.FakeLoanDao
import com.ivy.data.db.dao.fake.FakeLoanRecordDao
import com.ivy.data.db.dao.fake.FakeSettingsDao
import com.ivy.data.db.dao.fake.FakeTransactionDao
import com.ivy.data.db.dao.read.ExchangeRatesDao
import com.ivy.data.db.entity.AccountEntity
import com.ivy.data.db.entity.ExchangeRateEntity
import com.ivy.data.db.entity.LoanEntity
import com.ivy.data.db.entity.LoanRecordEntity
import com.ivy.data.db.entity.SettingsEntity
import com.ivy.data.db.entity.TransactionEntity
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.LoanType
import com.ivy.data.model.Expense
import com.ivy.data.model.Transaction
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.repository.TransactionRepository
import com.ivy.data.repository.mapper.TransactionMapper
import com.ivy.domain.usecase.fee.TransactionFeeUseCase
import com.ivy.legacy.datamodel.temp.toLegacyDomain
import com.ivy.legacy.domain.deprecated.logic.loantrasactions.LoanTransactionsCore
import com.ivy.ui.R
import com.ivy.wallet.domain.deprecated.logic.currency.ExchangeRatesLogic
import com.ivy.wallet.domain.deprecated.logic.loantrasactions.LTLoanMapper
import com.ivy.wallet.domain.deprecated.logic.loantrasactions.LTLoanRecordMapper
import com.ivy.wallet.domain.deprecated.logic.model.CreateLoanData
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.UUID

class LoanTransactionsTest {
    private val usd = AccountEntity(name = "USD", currency = "USD", color = 0)
    private val eur = AccountEntity(name = "EUR", currency = "EUR", color = 0)
    private val idr = AccountEntity(name = "IDR", currency = "IDR", color = 0)
    private val loan = LoanEntity(name = "Car", amount = 100.0, type = LoanType.LEND, accountId = usd.id)
    private val record = LoanRecordEntity(
        loanId = loan.id,
        amount = 160_000.0,
        dateTime = Instant.EPOCH,
        accountId = idr.id,
        convertedAmount = 10.0,
    )

    private val timeProvider = mockk<TimeProvider> {
        every { getZoneId() } returns ZoneId.of("Asia/Jakarta")
        every { utcNow() } returns Instant.parse("2026-12-23T05:00:00Z")
    }
    private val accountDao = FakeAccountDao()
    private val loanDao = FakeLoanDao()
    private val loanRecordDao = FakeLoanRecordDao()
    private val settingsDao = FakeSettingsDao()
    private val transactionDao = FakeTransactionDao()
    private val transactionRepo = mockk<TransactionRepository>(relaxed = true)
    private val transactionFee = mockk<TransactionFeeUseCase>(relaxed = true)
    private val ratesDao = mockk<ExchangeRatesDao> {
        coEvery { findByBaseCurrencyAndCurrency(any(), any()) } returns null
        rate("USD", "EUR", 0.8)
        rate("USD", "IDR", 16_000.0)
        rate("EUR", "IDR", 20_000.0)
    }

    private val core = LoanTransactionsCore(
        categoryRepository = mockk(relaxed = true),
        transactionDao = transactionDao,
        loanRecordDao = loanRecordDao,
        loanDao = loanDao,
        settingsDao = settingsDao,
        accountsDao = accountDao,
        exchangeRatesLogic = ExchangeRatesLogic(ratesDao),
        transactionRepo = transactionRepo,
        transactionMapper = TransactionMapper(
            mockk {
                coEvery { findById(any()) } returns Account(
                    id = AccountId(usd.id),
                    name = NotBlankTrimmedString.unsafe("USD"),
                    asset = AssetCode.USD,
                    color = ColorInt(0),
                    icon = null,
                    includeInBalance = true,
                    orderNum = 0.0,
                )
            }
        ),
        writeLoanRecordDao = loanRecordDao,
        writeLoanDao = loanDao,
        timeProvider = timeProvider,
        transactionFee = transactionFee,
        context = mockk {
            every { getString(R.string.k3_loan_category) } returns "Utang"
        },
    )
    private val mapper = LTLoanMapper(core, StandardTimeConverter(timeProvider))

    @Before
    fun setup() = runBlocking {
        settingsDao.save(settings("USD"))
        accountDao.saveMany(listOf(usd, eur, idr))
        loanDao.save(loan)
        loanRecordDao.save(record)
    }

    @Test
    fun `changing the loan currency converts its records again`() = runTest {
        mapper.recalculateLoanRecords(oldLoanAccountId = usd.id, newLoanAccountId = eur.id, loanId = loan.id)

        loanRecordDao.findById(record.id)!!.convertedAmount!! shouldBe (8.0 plusOrMinus 1e-9)
    }

    @Test
    fun `moving the loan transaction to another currency converts the records again`() = runTest {
        mapper.updateAssociatedLoan(
            com.ivy.base.legacy.Transaction(
                accountId = eur.id,
                type = TransactionType.EXPENSE,
                amount = 100.0.toBigDecimal(),
                loanId = loan.id,
            )
        )

        loanRecordDao.findById(record.id)!!.convertedAmount!! shouldBe (8.0 plusOrMinus 1e-9)
    }

    @Test
    fun `records follow a base currency change`() = runTest {
        core.baseCurrency() shouldBe "USD"
        settingsDao.deleteAll()
        settingsDao.save(settings("EUR"))

        core.baseCurrency() shouldBe "EUR"
    }

    @Test
    fun `the transaction of a new loan has the date of the loan`() = runTest {
        val saved = slot<Transaction>()
        coEvery { transactionRepo.save(capture(saved)) } returns Unit

        mapper.createAssociatedLoanTransaction(
            data = CreateLoanData(
                name = "Car",
                amount = 100.0,
                type = LoanType.LEND,
                color = Color.Red,
                icon = null,
                account = usd.toLegacyDomain(),
                note = null,
                createLoanTransaction = true,
                dateTime = LocalDateTime.parse("2026-11-01T09:00"),
            ),
            loanId = loan.id
        )

        saved.captured.time shouldBe Instant.parse("2026-11-01T02:00:00Z")
    }

    @Test
    fun `changing the loan type turns the transactions of its records around`() = runTest {
        val payment = TransactionEntity(
            accountId = usd.id,
            type = TransactionType.INCOME,
            amount = 10.0,
            dateTime = Instant.EPOCH,
            loanId = loan.id,
            loanRecordId = record.id,
            title = "Rent",
        )
        transactionDao.save(payment)
        val saved = slot<Transaction>()
        coEvery { transactionRepo.save(capture(saved)) } returns Unit

        mapper.editAssociatedLoanTransaction(
            loan = loan.toLegacyDomain().copy(type = LoanType.BORROW),
            transaction = null
        )

        saved.captured.id.value shouldBe payment.id
        (saved.captured is Expense) shouldBe true
        saved.captured.title?.value shouldBe "Rent"
        coVerifyOrder {
            transactionFee.follow(saved.captured)
            transactionRepo.save(saved.captured)
        }
    }

    @Test
    fun `clearing the note of a record clears the title of its transaction`() = runTest {
        transactionDao.save(
            TransactionEntity(
                accountId = usd.id,
                type = TransactionType.INCOME,
                amount = 10.0,
                dateTime = Instant.EPOCH,
                loanId = loan.id,
                loanRecordId = record.id,
                title = "Rent",
            )
        )
        val saved = slot<Transaction>()
        coEvery { transactionRepo.save(capture(saved)) } returns Unit

        LTLoanRecordMapper(core).editAssociatedLoanRecordTransaction(
            loan = loan.toLegacyDomain(),
            loanRecord = record.toLegacyDomain().copy(note = null),
            createLoanRecordTransaction = true
        )

        saved.captured.title shouldBe null
    }

    private fun ExchangeRatesDao.rate(base: String, currency: String, rate: Double) {
        coEvery { findByBaseCurrencyAndCurrency(base, currency) } returns ExchangeRateEntity(base, currency, rate)
    }

    private fun settings(currency: String) = SettingsEntity(
        theme = Theme.AUTO,
        currency = currency,
        bufferAmount = 0.0,
        name = "",
        id = UUID.randomUUID()
    )
}
