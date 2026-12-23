package com.ivy.loans.loandetails

import com.ivy.base.legacy.Theme
import com.ivy.base.model.LoanRecordType
import com.ivy.base.time.impl.DeviceTimeProvider
import com.ivy.data.db.dao.read.LoanRecordDao
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.db.dao.write.WriteLoanRecordDao
import com.ivy.data.db.entity.LoanRecordEntity
import com.ivy.data.db.entity.SettingsEntity
import com.ivy.data.model.LoanType
import com.ivy.data.repository.TransactionRepository
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.datamodel.Loan
import com.ivy.loans.loandetails.events.LoanModalEvent
import com.ivy.loans.loandetails.events.LoanRecordModalEvent
import com.ivy.navigation.LoanDetailsScreen
import com.ivy.ui.testing.runAsyncTest
import com.ivy.wallet.domain.action.account.AccountsAct
import com.ivy.wallet.domain.action.loan.LoanByIdAct
import com.ivy.wallet.domain.deprecated.logic.LoanCreator
import com.ivy.wallet.domain.deprecated.logic.LoanRecordCreator
import com.ivy.wallet.domain.deprecated.logic.loantrasactions.LTLoanMapper
import com.ivy.wallet.domain.deprecated.logic.loantrasactions.LTLoanRecordMapper
import com.ivy.wallet.domain.deprecated.logic.loantrasactions.LoanTransactionsLogic
import com.ivy.wallet.domain.deprecated.logic.model.CreateLoanRecordData
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.mockk
import java.time.Instant
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.time.Duration.Companion.seconds
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.delay
import org.junit.Before
import org.junit.Test

class LoanDetailsViewModelTest {
    private val account = Account(name = "Cash", color = 0, currency = "USD")
    private val loan =
        Loan(name = "Car", amount = 100.0, type = LoanType.BORROW, accountId = account.id)
    private val records = CopyOnWriteArrayList<LoanRecordEntity>()
    private val transactionRepository = mockk<TransactionRepository>()
    private val loanRecordMapper = mockk<LTLoanRecordMapper>(relaxed = true)

    private lateinit var viewModel: LoanDetailsViewModel

    @Before
    fun setup() {
        val settingsDao = mockk<SettingsDao>()
        coEvery { settingsDao.findFirst() } returns SettingsEntity(Theme.AUTO, "USD", 0.0, "")
        val accountsAct = mockk<AccountsAct>()
        coEvery { accountsAct(Unit) } returns persistentListOf(account)
        val loanByIdAct = mockk<LoanByIdAct>()
        coEvery { loanByIdAct(loan.id) } returns loan
        val loanRecordDao = mockk<LoanRecordDao>()
        coEvery { loanRecordDao.findAllByLoanId(loan.id) } answers { records.toList() }
        val recordWriter = mockk<WriteLoanRecordDao>()
        coEvery { recordWriter.save(any()) } answers { records += firstArg<LoanRecordEntity>() }
        coEvery { transactionRepository.findLoanTransaction(any()) } returns null
        coEvery { transactionRepository.findLoanRecordTransaction(any()) } returns null
        coEvery { loanRecordMapper.calculateConvertedAmount(any(), any()) } returns null
        viewModel = LoanDetailsViewModel(
            loanRecordDao = loanRecordDao,
            loanCreator = LoanCreator(mockk(), mockk(relaxed = true)),
            loanRecordCreator = LoanRecordCreator(recordWriter),
            settingsDao = settingsDao,
            transactionRepository = transactionRepository,
            transactionMapper = mockk(),
            accountCreator = mockk(),
            loanTransactionsLogic = LoanTransactionsLogic(
                Loan = mockk<LTLoanMapper>(relaxed = true),
                LoanRecord = loanRecordMapper,
            ),
            nav = mockk(),
            accountsAct = accountsAct,
            loanByIdAct = loanByIdAct,
            timeConverter = mockk(),
            timeProvider = DeviceTimeProvider(),
            dateTimePicker = mockk(),
        )
        viewModel.screen = LoanDetailsScreen(loan.id)
    }

    @Test
    fun `the wait dialog closes when the loan is saved`() {
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().loan shouldBe loan }

            viewModel.onEvent(LoanModalEvent.PerformCalculation)
            eventually(3.seconds) { state().waitModalVisible shouldBe true }
            viewModel.onEvent(LoanModalEvent.OnEditLoanModal(loan, false))

            eventually(3.seconds) { state().waitModalVisible shouldBe false }
        }
    }

    @Test
    fun `a new record shows its transaction`() {
        coEvery {
            loanRecordMapper.createAssociatedLoanRecordTransaction(any(), any(), any())
        } coAnswers {
            delay(300)
            coEvery { transactionRepository.findLoanRecordTransaction(any()) } returns mockk()
        }
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().loan shouldBe loan }

            viewModel.onEvent(
                LoanRecordModalEvent.OnCreateLoanRecord(
                    CreateLoanRecordData(
                        note = null,
                        amount = 5.0,
                        dateTime = Instant.EPOCH,
                        account = account,
                        createLoanRecordTransaction = true,
                        loanRecordType = LoanRecordType.DECREASE,
                    )
                )
            )

            eventually(3.seconds) {
                state().displayLoanRecords.map { it.loanRecordTransaction } shouldBe listOf(true)
            }
        }
    }
}
