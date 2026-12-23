package com.ivy.loans.loan

import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.legacy.Theme
import com.ivy.base.model.LoanRecordType
import com.ivy.base.time.impl.DeviceTimeProvider
import com.ivy.data.db.dao.read.LoanRecordDao
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.db.dao.write.WriteLoanDao
import com.ivy.data.db.entity.LoanEntity
import com.ivy.data.db.entity.LoanRecordEntity
import com.ivy.data.db.entity.SettingsEntity
import com.ivy.data.model.LoanType
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.datamodel.Loan
import com.ivy.ui.testing.runAsyncTest
import com.ivy.wallet.domain.action.account.AccountsAct
import com.ivy.wallet.domain.action.loan.LoansAct
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import java.time.Instant
import java.util.UUID
import kotlin.time.Duration.Companion.seconds
import kotlinx.collections.immutable.persistentListOf
import org.junit.Before
import org.junit.Test

class LoanViewModelTest {
    private val dollar = Account(name = "Dollar", color = 0, currency = "USD")
    private val euro = Account(name = "Euro", color = 0, currency = "EUR")
    private val sharedPrefs = mockk<SharedPrefs>()

    private val loansAct = mockk<LoansAct>()
    private val loanRecordDao = mockk<LoanRecordDao>()
    private val loanWriter = mockk<WriteLoanDao>()
    private lateinit var viewModel: LoanViewModel

    @Before
    fun setup() {
        val settingsDao = mockk<SettingsDao>()
        coEvery { settingsDao.findFirst() } returns SettingsEntity(Theme.AUTO, "USD", 0.0, "")
        val accountsAct = mockk<AccountsAct>()
        coEvery { accountsAct(Unit) } returns persistentListOf(dollar, euro)
        coEvery { loanRecordDao.findAllByLoanId(any()) } returns emptyList()
        coEvery { loansAct(Unit) } returns persistentListOf(
            Loan(name = "A", amount = 10.0, type = LoanType.LEND, accountId = dollar.id),
            Loan(name = "B", amount = 10.0, type = LoanType.LEND, accountId = euro.id),
        )
        every { sharedPrefs.getString(any(), any()) } returns null
        viewModel = LoanViewModel(
            loanRecordDao = loanRecordDao,
            settingsDao = settingsDao,
            loanCreator = mockk(),
            sharedPrefs = sharedPrefs,
            accountCreator = mockk(),
            loanTransactionsLogic = mockk(),
            loansAct = loansAct,
            accountsAct = accountsAct,
            loanWriter = loanWriter,
            timeConverter = mockk(),
            timeProvider = DeviceTimeProvider(),
            dateTimePicker = mockk(),
        )
    }

    @Test
    fun `reordering one tab keeps the order numbers unique`() {
        val saved = mutableListOf<LoanEntity>()
        coEvery { loanWriter.save(capture(saved)) } returns Unit
        coEvery { loansAct(Unit) } returns persistentListOf(
            Loan(name = "A", amount = 10.0, type = LoanType.LEND, accountId = dollar.id),
            Loan(name = "Paid", amount = 0.0, type = LoanType.LEND, accountId = dollar.id),
            Loan(name = "B", amount = 10.0, type = LoanType.LEND, accountId = euro.id),
        )
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().pendingLoans.size shouldBe 3 }

            // Without "Paid", as if it was on the other tab
            val (a, _, b) = state().pendingLoans
            viewModel.onEvent(LoanScreenEvent.OnReordered(listOf(b, a)))

            eventually(5.seconds) {
                saved.map { it.name to it.orderNum } shouldBe listOf("B" to 0.0, "Paid" to 1.0, "A" to 2.0)
            }
        }
    }

    @Test
    fun `a loan is completed when its records add up to it`() {
        val loan = Loan(name = "A", amount = 30.3, type = LoanType.LEND, accountId = dollar.id)
        coEvery { loansAct(Unit) } returns persistentListOf(loan)
        coEvery { loanRecordDao.findAllByLoanId(loan.id) } returns listOf(10.1, 20.2).map {
            LoanRecordEntity(
                loanId = loan.id,
                amount = it,
                dateTime = Instant.EPOCH,
                loanRecordType = LoanRecordType.DECREASE,
            )
        }
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().completedLoans.map { it.loan } shouldBe listOf(loan) }
        }
    }

    @Test
    fun `the first account is selected when the last used one was deleted`() {
        every { sharedPrefs.getString(any(), any()) } returns UUID.randomUUID().toString()
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().pendingLoans.size shouldBe 2 }

            state().selectedAccount shouldBe dollar
        }
    }

    @Test
    fun `the new loan sheet knows the base currency apart from the account currency`() {
        every { sharedPrefs.getString(any(), any()) } returns euro.id.toString()
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().pendingLoans.size shouldBe 2 }

            viewModel.onEvent(LoanScreenEvent.OnAddLoan(LoanType.LEND))

            eventually(3.seconds) {
                state().loanModalData?.baseCurrency shouldBe "EUR"
                state().loanModalData?.appBaseCurrency shouldBe "USD"
            }
        }
    }
}
