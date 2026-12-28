package com.ivy.loans.loandetails

import com.ivy.base.legacy.Theme
import com.ivy.base.model.LoanRecordType
import com.ivy.base.time.impl.DeviceTimeProvider
import com.ivy.base.time.impl.StandardTimeConverter
import com.ivy.data.DataObserver
import com.ivy.data.db.dao.read.LoanDao
import com.ivy.data.db.dao.read.LoanRecordDao
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.db.dao.read.TransactionDao
import com.ivy.data.db.entity.LoanEntity
import com.ivy.data.db.entity.LoanRecordEntity
import com.ivy.data.db.entity.SettingsEntity
import com.ivy.data.model.LoanType
import com.ivy.data.model.primitive.AssetCode
import com.ivy.domain.money.MoneyContext
import com.ivy.domain.money.MoneyContextUseCase
import com.ivy.domain.usecase.loan.LoanSideStore
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.datamodel.Loan
import com.ivy.legacy.domain.deprecated.logic.loantrasactions.SaveLoanUseCase
import com.ivy.legacy.domain.undo.DeleteLoanUseCase
import com.ivy.legacy.domain.undo.UndoToken
import com.ivy.ui.testing.runAsyncTest
import com.ivy.wallet.domain.action.account.AccountsAct
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.collections.immutable.persistentListOf
import org.junit.Before
import org.junit.Test
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import kotlin.time.Duration.Companion.seconds

class LoanDetailsViewModelTest {
    private val cash = Account(name = "Cash", color = 0, currency = "IDR")
    private val bank = Account(name = "Bank", color = 0, currency = "IDR")
    private val dollar = Account(name = "Dollar", color = 0, currency = "USD")
    private val loan = Loan(
        name = "Car",
        amount = 30.3,
        type = LoanType.LEND,
        accountId = cash.id,
        color = 0,
    )
    private var stored: LoanEntity? = loan.toEntity()
    private var records = emptyList<LoanRecordEntity>()
    private var hasRate = true
    private val saveLoan = mockk<SaveLoanUseCase>()
    private val deleteLoan = mockk<DeleteLoanUseCase>()
    private val sideStore = LoanSideStore()
    private lateinit var viewModel: LoanDetailsViewModel

    @Before
    fun setup() {
        val loanDao = mockk<LoanDao>()
        coEvery { loanDao.findById(loan.id) } answers { stored }
        val loanRecordDao = mockk<LoanRecordDao>()
        coEvery { loanRecordDao.findAllByLoanId(loan.id) } answers { records }
        val transactionDao = mockk<TransactionDao>()
        coEvery { transactionDao.findAllByLoanId(any()) } returns emptyList()
        coEvery { transactionDao.findLoanRecordTransaction(any()) } returns null
        val settingsDao = mockk<SettingsDao>()
        coEvery { settingsDao.findFirst() } returns SettingsEntity(Theme.AUTO, "IDR", 0.0, "")
        val accountsAct = mockk<AccountsAct>()
        coEvery { accountsAct(Unit) } returns persistentListOf(cash, bank, dollar)
        val moneyContext = mockk<MoneyContextUseCase>()
        coEvery { moneyContext() } answers {
            MoneyContext(
                today = LocalDate.of(2026, 12, 24),
                base = AssetCode.unsafe("IDR"),
                decimals = 0,
                knownCategories = emptySet(),
                dayOf = { LocalDate.of(2026, 12, 24) },
                toBase = { value ->
                    when {
                        value.asset.code == "IDR" -> BigDecimal.ONE
                        hasRate -> BigDecimal("10")
                        else -> null
                    }
                },
            )
        }
        viewModel = LoanDetailsViewModel(
            loanDao = loanDao,
            loanRecordDao = loanRecordDao,
            transactionDao = transactionDao,
            settingsDao = settingsDao,
            accountsAct = accountsAct,
            moneyContext = moneyContext,
            saveLoan = saveLoan,
            deleteLoan = deleteLoan,
            undoUseCase = mockk(relaxed = true),
            sideStore = sideStore,
            timeConverter = StandardTimeConverter(DeviceTimeProvider()),
            dataObserver = DataObserver(),
        )
    }

    private fun record(amount: Double) = LoanRecordEntity(
        loanId = loan.id,
        amount = amount,
        dateTime = Instant.EPOCH,
        loanRecordType = LoanRecordType.DECREASE,
    )

    private fun test(block: suspend (() -> LoanPageState) -> Unit) {
        viewModel.runAsyncTest { state ->
            viewModel.onEvent(LoanPageEvent.Load(loan.id))
            eventually(5.seconds) { state().page?.loan?.id shouldBe loan.id }
            block(state)
        }
    }

    @Test
    fun `paid parts that add up to the loan leave nothing open`() {
        // 30.299999999999997 as a sum of Doubles
        records = listOf(record(10.1), record(20.2))
        test { state ->
            state().page?.sum?.rest?.signum() shouldBe 0
        }
    }

    @Test
    fun `the date is that of the next coupon`() {
        stored = loan.copy(amount = 30.0, installments = 3).toEntity()
        records = listOf(record(10.0))
        val saved = slot<Loan>()
        coEvery { saveLoan.loan(capture(saved), false) } returns true
        test {
            viewModel.onEvent(LoanPageEvent.SetDue(LocalDate.of(2027, 1, 28)) {})

            // January 2027 is the second coupon, the first was due a month before
            eventually(5.seconds) {
                saved.captured.dueMonth shouldBe 2027 * 12 - 1
                saved.captured.dueDay shouldBe 28
            }
        }
    }

    @Test
    fun `an account of the same currency is saved at once`() {
        coEvery { saveLoan.loan(any<Loan>(), false) } returns true
        test { state ->
            viewModel.onEvent(LoanPageEvent.PickAccount(bank.id, onNoRate = {}, onFailed = {}))

            eventually(5.seconds) {
                coVerify { saveLoan.loan(match<Loan> { it.accountId == bank.id }, false) }
                state().ask shouldBe null
            }
        }
    }

    @Test
    fun `an account of another currency asks before it moves the loan`() {
        coEvery { saveLoan.loan(any<Loan>(), false) } returns true
        test { state ->
            viewModel.onEvent(LoanPageEvent.PickAccount(dollar.id, onNoRate = {}, onFailed = {}))
            eventually(5.seconds) {
                state().ask?.newRest shouldBe 3.0
                state().ask?.newCurrency shouldBe "USD"
            }
            coVerify(exactly = 0) { saveLoan.loan(any<Loan>(), any()) }

            viewModel.onEvent(LoanPageEvent.Move(dollar.id) {})

            eventually(5.seconds) {
                coVerify { saveLoan.loan(match<Loan> { it.accountId == dollar.id }, false) }
                state().isMoving shouldBe false
            }
        }
    }

    @Test
    fun `without a rate the account stays`() {
        hasRate = false
        var missing: String? = null
        test { state ->
            viewModel.onEvent(
                LoanPageEvent.PickAccount(dollar.id, onNoRate = { missing = it }, onFailed = {})
            )

            eventually(5.seconds) { missing shouldBe "USD" }
            state().ask shouldBe null
        }
    }

    @Test
    fun `a change that is not saved says so`() {
        var failures = 0
        coEvery { saveLoan.loan(any<Loan>(), false) } returns false
        test { state ->
            viewModel.onEvent(LoanPageEvent.Rename("Bus") { failures++ })

            eventually(5.seconds) { failures shouldBe 1 }
            state().page?.loan?.name shouldBe "Car"
        }
    }

    @Test
    fun `a deleted loan is gone and its side stays`() {
        var undoable = false
        coEvery { deleteLoan.loan(loan.id) } answers {
            stored = null
            UndoToken()
        }
        test { state ->
            viewModel.onEvent(LoanPageEvent.Delete(onDeleted = { undoable = true }, onFailed = {}))

            eventually(5.seconds) { state().isGone shouldBe true }
            undoable shouldBe true
            sideStore.side.value shouldBe LoanType.LEND
        }
    }
}
