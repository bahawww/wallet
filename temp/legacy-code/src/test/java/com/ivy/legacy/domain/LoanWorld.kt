package com.ivy.legacy.domain

import android.content.Context
import com.ivy.base.legacy.Theme
import com.ivy.base.model.TransactionType
import com.ivy.data.db.DatabaseTransaction
import com.ivy.data.db.dao.fake.FakeLoanDao
import com.ivy.data.db.dao.fake.FakeLoanRecordDao
import com.ivy.data.db.dao.fake.FakePlannedPaymentDao
import com.ivy.data.db.dao.fake.FakeTagAssociationDao
import com.ivy.data.db.dao.read.ExchangeRatesDao
import com.ivy.data.db.entity.ExchangeRateEntity
import com.ivy.data.db.entity.SettingsEntity
import com.ivy.data.db.entity.TagAssociationEntity
import com.ivy.data.db.entity.TransactionEntity
import com.ivy.data.model.Tag
import com.ivy.data.model.TagId
import com.ivy.data.model.primitive.AssociationId
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.repository.TagRepository
import com.ivy.domain.usecase.fee.TransactionFeeUseCase
import com.ivy.legacy.domain.deprecated.logic.loantrasactions.LoanTransactionsCore
import com.ivy.legacy.domain.deprecated.logic.loantrasactions.SaveLoanUseCase
import com.ivy.legacy.domain.undo.BillsUseCase
import com.ivy.legacy.domain.undo.DeleteLoanUseCase
import com.ivy.legacy.domain.undo.DeleteTransactionUseCase
import com.ivy.legacy.domain.undo.UndoToken
import com.ivy.legacy.domain.undo.UndoUseCase
import com.ivy.ui.R
import com.ivy.wallet.android.notification.NotificationService
import com.ivy.wallet.domain.deprecated.logic.PlannedPaymentsGenerator
import com.ivy.wallet.domain.deprecated.logic.PlannedPaymentsLogic
import com.ivy.wallet.domain.deprecated.logic.currency.ExchangeRatesLogic
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers

/** [LedgerFixture] with loans, planned payments, their actions and Batalin. */
internal class LoanWorld(val ledger: LedgerFixture = LedgerFixture()) {
    val loanDao = FakeLoanDao()
    val recordDao = FakeLoanRecordDao()
    val ruleDao = FakePlannedPaymentDao()
    val tagDao = FakeTagAssociationDao()
    val rates = mockk<ExchangeRatesDao> {
        coEvery { findByBaseCurrencyAndCurrency(any(), any()) } returns null
        coEvery { findByBaseCurrencyAndCurrency("USD", "EUR") } returns
            ExchangeRateEntity("USD", "EUR", 0.8)
    }
    private val notifications = mockk<NotificationService>(relaxed = true)

    private val strings = mapOf(
        R.string.k3_loan_tx_lent to "Pinjemin %s",
        R.string.k3_loan_tx_borrowed to "Ngutang ke %s",
        R.string.k3_loan_tx_paid_me to "%s bayar",
        R.string.k3_loan_tx_i_paid to "Bayar ke %s",
        R.string.k3_loan_tx_interest_from to "Bunga dari %s",
        R.string.k3_loan_tx_interest_to to "Bunga ke %s",
        R.string.k3_loan_tx_return_to to "Balikin ke %s",
        R.string.k3_loan_tx_return_from to "%s balikin",
    )
    private val context = mockk<Context> {
        every { getString(R.string.k3_loan_category) } returns "Utang"
        every { getString(any(), any()) } answers {
            strings.getValue(firstArg()).format((secondArg<Array<Any>>())[0])
        }
    }

    private val databaseTransaction = DatabaseTransaction { it() }
    private val transactionDao = ledger.transactionDao
    private val repository = ledger.transactionRepository

    private val tags = mockk<TagRepository> {
        coEvery { findByAssociatedId(any<AssociationId>()) } coAnswers {
            val id = firstArg<AssociationId>().value
            tagDao.findAll().filter { it.associatedId == id }.map {
                Tag(
                    id = TagId(it.tagId),
                    name = NotBlankTrimmedString.unsafe("tag"),
                    description = null,
                    color = ColorInt(0),
                    icon = null,
                    orderNum = 0.0,
                    creationTimestamp = Instant.EPOCH,
                )
            }
        }
        coEvery { removeTagAssociation(any(), any()) } coAnswers {
            tagDao.deleteId(secondArg<TagId>().value, firstArg<AssociationId>().value)
        }
    }

    val generator = PlannedPaymentsGenerator(
        ledger.transactionMapper,
        repository,
        ledger.timeProvider,
        notifications,
        transactionDao,
        ledger.dataObserver,
    )
    private val plannedPayments = PlannedPaymentsLogic(
        plannedPaymentRuleDao = ruleDao,
        transactionDao = transactionDao,
        settingsDao = ledger.settingsDao,
        exchangeRatesLogic = mockk(),
        accountDao = ledger.accountDao,
        transactionMapper = ledger.transactionMapper,
        plannedPaymentRuleWriter = ruleDao,
        transactionRepository = repository,
        timeProvider = ledger.timeProvider,
        notificationService = notifications,
        plannedPaymentsGenerator = generator,
        tagRepository = tags,
        dataObserver = ledger.dataObserver,
    )

    val core = LoanTransactionsCore(
        categoryRepository = ledger.categoryRepository,
        transactionDao = transactionDao,
        loanRecordDao = recordDao,
        loanDao = loanDao,
        settingsDao = ledger.settingsDao,
        accountsDao = ledger.accountDao,
        exchangeRatesLogic = ExchangeRatesLogic(rates),
        transactionRepo = repository,
        transactionMapper = ledger.transactionMapper,
        writeLoanRecordDao = recordDao,
        writeLoanDao = loanDao,
        timeProvider = ledger.timeProvider,
        transactionFee = TransactionFeeUseCase(repository, ledger.categoryRepository),
        context = context,
    )
    val save = SaveLoanUseCase(
        databaseTransaction = databaseTransaction,
        loanDao = loanDao,
        loanWriter = loanDao,
        loanRecordDao = recordDao,
        loanRecordWriter = recordDao,
        transactionDao = transactionDao,
        accountDao = ledger.accountDao,
        accountRepository = ledger.accountRepository,
        currencyRepository = ledger.currencyRepository,
        exchangeRatesDao = rates,
        core = core,
        timeConverter = ledger.timeConverter,
        dataObserver = ledger.dataObserver,
        context = context,
    )
    val deleteTransaction = DeleteTransactionUseCase(
        databaseTransaction = databaseTransaction,
        transactionDao = transactionDao,
        loanRecordDao = recordDao,
        loanRecordWriter = recordDao,
        plannedPaymentsLogic = plannedPayments,
        dataObserver = ledger.dataObserver,
    )
    val deleteLoan = DeleteLoanUseCase(
        databaseTransaction = databaseTransaction,
        loanDao = loanDao,
        loanWriter = loanDao,
        loanRecordDao = recordDao,
        loanRecordWriter = recordDao,
        transactionDao = transactionDao,
        transactionRepository = repository,
        dataObserver = ledger.dataObserver,
    )
    val bills = BillsUseCase(
        databaseTransaction = databaseTransaction,
        transactionDao = transactionDao,
        transactionRepository = repository,
        accountRepository = ledger.accountRepository,
        ruleDao = ruleDao,
        tagAssociationDao = tagDao,
        tagWriter = tagDao,
        plannedPaymentsLogic = plannedPayments,
        dataObserver = ledger.dataObserver,
    )
    private val undo = UndoUseCase(
        scope = CoroutineScope(Dispatchers.Unconfined),
        databaseTransaction = databaseTransaction,
        transactionWriter = transactionDao,
        ruleWriter = ruleDao,
        loanWriter = loanDao,
        loanRecordWriter = recordDao,
        tagWriter = tagDao,
        dataObserver = ledger.dataObserver,
    )

    suspend fun prepare(): LoanWorld = apply {
        ledger.settingsDao.save(SettingsEntity(Theme.AUTO, "USD", 0.0, ""))
        ledger.prepare()
    }

    suspend fun undo(token: UndoToken) {
        undo.launch(token) { error("Batalin failed") }.join()
    }

    /** Every row of every table that the actions write, in no order. */
    suspend fun rows(): List<Any> {
        val transactions = transactionDao.findAll() +
            transactionDao.findByIsSyncedAndIsDeleted(synced = false, deleted = true)
        return (
            transactions + loanDao.findAll() + recordDao.findAll() + ruleDao.findAll() +
                ruleDao.findStopped() + tagDao.findAll()
            ).sortedBy { it.toString() }
    }

    suspend fun balance(account: UUID = ledger.bank.id): Double = transactionDao.findAll()
        .filter { it.dateTime != null && it.accountId == account }
        .sumOf { if (it.type == TransactionType.INCOME) it.amount else -it.amount }

    suspend fun tag(associatedId: UUID, tagId: UUID = UUID.randomUUID()): TagAssociationEntity =
        TagAssociationEntity(tagId, associatedId, Instant.EPOCH, false).also { tagDao.save(it) }

    suspend fun transactionsOfLoan(loanId: UUID): List<TransactionEntity> =
        transactionDao.findAllByLoanId(loanId)
}
