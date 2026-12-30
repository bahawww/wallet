package com.ivy.loans.loan

import com.ivy.base.model.LoanRecordType
import com.ivy.base.legacy.Theme
import com.ivy.data.DataObserver
import com.ivy.data.db.dao.read.LoanRecordDao
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.db.dao.write.WriteLoanDao
import com.ivy.data.db.entity.LoanEntity
import com.ivy.data.db.entity.LoanRecordEntity
import com.ivy.data.db.entity.SettingsEntity
import com.ivy.data.model.LoanType
import com.ivy.domain.usecase.loan.LoanSideStore
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.datamodel.Loan
import com.ivy.ui.testing.runAsyncTest
import com.ivy.wallet.domain.action.account.AccountsAct
import com.ivy.wallet.domain.action.loan.LoansAct
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.delay
import org.junit.Before
import org.junit.Test
import java.time.Instant
import kotlin.time.Duration.Companion.seconds

class LoanViewModelTest {
    private val dollar = Account(name = "Dollar", color = 0, currency = "USD")
    private val loansAct = mockk<LoansAct>()
    private val loanRecordDao = mockk<LoanRecordDao>()
    private val loanWriter = mockk<WriteLoanDao>()
    private val sideStore = LoanSideStore()
    private lateinit var viewModel: LoanViewModel

    private fun loan(name: String, amount: Double, type: LoanType = LoanType.LEND): Loan =
        Loan(name = name, amount = amount, type = type, accountId = dollar.id)

    @Before
    fun setup() {
        val settingsDao = mockk<SettingsDao>()
        coEvery { settingsDao.findFirst() } returns SettingsEntity(Theme.AUTO, "USD", 0.0, "")
        val accountsAct = mockk<AccountsAct>()
        coEvery { accountsAct(Unit) } returns persistentListOf(dollar)
        coEvery { loanRecordDao.findAllByLoanId(any()) } returns emptyList()
        viewModel = LoanViewModel(
            loansAct = loansAct,
            accountsAct = accountsAct,
            loanRecordDao = loanRecordDao,
            settingsDao = settingsDao,
            loanWriter = loanWriter,
            sideStore = sideStore,
            dataObserver = DataObserver(),
        )
    }

    @Test
    fun `reordering keeps the loans that are not shown in their places`() {
        val saved = mutableListOf<LoanEntity>()
        coEvery { loanWriter.saveMany(any()) } answers { saved.addAll(firstArg<List<LoanEntity>>()) }
        coEvery { loansAct(Unit) } returns persistentListOf(
            loan("A", 10.0),
            loan("Paid", 0.0),
            loan("B", 10.0),
        )
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().open.size shouldBe 2 }

            val (a, b) = state().open
            viewModel.onEvent(LoanScreenEvent.Reorder(listOf(b.loan.id, a.loan.id)) {})

            eventually(5.seconds) {
                saved.map { it.name to it.orderNum } shouldBe listOf("B" to 0.0, "Paid" to 1.0, "A" to 2.0)
                state().open.map { it.loan.name } shouldBe listOf("B", "A")
            }
        }
    }

    @Test
    fun `a loan is paid off when its records add up to it`() {
        val loan = loan("A", 30.3)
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
            eventually(5.seconds) { state().paidOff.map { it.loan } shouldBe listOf(loan) }
        }
    }

    @Test
    fun `the side with the only open loan opens first and stays`() {
        coEvery { loansAct(Unit) } returns persistentListOf(loan("A", 10.0, LoanType.BORROW))
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) {
                state().side shouldBe LoanType.BORROW
                sideStore.side.value shouldBe LoanType.BORROW
            }

            viewModel.onEvent(LoanScreenEvent.SetSide(LoanType.LEND))

            eventually(5.seconds) { state().side shouldBe LoanType.LEND }
        }
    }

    @Test
    fun `returning to Loans keeps loaded state on the first frame and refreshes silently`() {
        coEvery { loansAct(Unit) } returns persistentListOf(loan("A", 10.0))
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) {
                state().isLoading shouldBe false
                state().open.single().loan.amount shouldBe 10.0
            }
        }

        coEvery { loansAct(Unit) } coAnswers {
            delay(200)
            persistentListOf(loan("A", 25.0))
        }
        viewModel.runAsyncTest { state ->
            state().isLoading shouldBe false
            state().open.single().loan.amount shouldBe 10.0
            eventually(5.seconds) { state().open.single().loan.amount shouldBe 25.0 }
            state().isLoading shouldBe false
        }
    }
}
