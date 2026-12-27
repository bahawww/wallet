package com.ivy.legacy.domain.deprecated.logic.loantrasactions

import android.content.Context
import androidx.compose.ui.graphics.toArgb
import com.ivy.base.legacy.Transaction
import com.ivy.base.model.LoanRecordType
import com.ivy.base.time.TimeConverter
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.db.DatabaseTransaction
import com.ivy.data.db.dao.read.AccountDao
import com.ivy.data.db.dao.read.ExchangeRatesDao
import com.ivy.data.db.dao.read.LoanDao
import com.ivy.data.db.dao.read.LoanRecordDao
import com.ivy.data.db.dao.read.TransactionDao
import com.ivy.data.db.dao.write.WriteLoanDao
import com.ivy.data.db.dao.write.WriteLoanRecordDao
import com.ivy.data.db.entity.LoanEntity
import com.ivy.data.db.entity.LoanRecordEntity
import com.ivy.data.model.LoanType
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CurrencyRepository
import com.ivy.domain.money.LoanStep
import com.ivy.domain.money.LoanStepKind
import com.ivy.domain.money.LoanSum
import com.ivy.domain.money.couponDate
import com.ivy.domain.money.currencyDecimals
import com.ivy.domain.money.loanSum
import com.ivy.domain.money.movedLoan
import com.ivy.legacy.datamodel.Loan
import com.ivy.legacy.datamodel.LoanRecord
import com.ivy.legacy.datamodel.temp.toLegacyDomain
import com.ivy.ui.R
import com.ivy.wallet.domain.deprecated.logic.model.CreateLoanData
import com.ivy.wallet.domain.deprecated.logic.model.CreateLoanRecordData
import dagger.hilt.android.qualifiers.ApplicationContext
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import timber.log.Timber
import kotlin.coroutines.cancellation.CancellationException

/**
 * Adds and edits loans and their records together with their transactions, each in one database
 * transaction: all of it or nothing. Null or false means that nothing was changed.
 */
@Suppress("LongParameterList", "TooManyFunctions")
class SaveLoanUseCase @Inject constructor(
    private val databaseTransaction: DatabaseTransaction,
    private val loanDao: LoanDao,
    private val loanWriter: WriteLoanDao,
    private val loanRecordDao: LoanRecordDao,
    private val loanRecordWriter: WriteLoanRecordDao,
    private val transactionDao: TransactionDao,
    private val accountDao: AccountDao,
    private val accountRepository: AccountRepository,
    private val currencyRepository: CurrencyRepository,
    private val exchangeRatesDao: ExchangeRatesDao,
    private val core: LoanTransactionsCore,
    private val timeConverter: TimeConverter,
    private val dataObserver: DataObserver,
    @ApplicationContext
    private val context: Context,
) {
    /** A new loan takes its place by its due date. */
    suspend fun loan(data: CreateLoanData): UUID? {
        if (data.name.isBlank() || data.amount <= 0) return null
        val loan = Loan(
            name = data.name.trim(),
            amount = data.amount,
            type = data.type,
            color = data.color.toArgb(),
            icon = data.icon,
            accountId = data.account?.id,
            note = data.note?.trim(),
            dateTime = data.dateTime,
            installments = data.installments,
            dueMonth = data.dueMonth,
            dueDay = data.dueDay,
        ).toEntity()

        val isSaved = write { category ->
            insert(loan)
            if (data.createLoanTransaction) {
                writeTransaction(loan, record = null, existing = null, category = category)
            }
        }
        return loan.id.takeIf { isSaved }
    }

    /**
     * With [hasTransaction] the loan has a transaction afterwards. An account of another currency
     * moves the loan into that currency with the rate of today, and fails without a rate.
     */
    suspend fun loan(edited: Loan, hasTransaction: Boolean): Boolean {
        if (edited.name.isBlank() || edited.amount <= 0) return false
        return write { category ->
            val stored = checkNotNull(loanDao.findById(edited.id)) { "The loan is gone" }
            val loan = inNewCurrency(
                old = stored,
                new = edited.toEntity().copy(name = edited.name.trim()),
            )
            loanWriter.save(loan)

            val existing = transactionDao.findAllByLoanId(loan.id)
                .firstOrNull { it.loanRecordId == null }
                ?.toLegacyDomain()
            if (hasTransaction) {
                writeTransaction(
                    loan = loan,
                    record = null,
                    existing = existing,
                    category = category,
                    isNoteChanged = stored.note != loan.note,
                    isDateChanged = stored.dateTime != loan.dateTime,
                )
            } else {
                deleteTransaction(loan, existing)
            }
            if (stored.name != loan.name || stored.type != loan.type) {
                renameRecordTransactions(loan, category)
            }
        }
    }

    /** `convertedAmount` is saved as the form made it. */
    suspend fun record(loanId: UUID, data: CreateLoanRecordData): UUID? {
        if (data.amount <= 0) return null
        val record = LoanRecord(
            loanId = loanId,
            amount = data.amount,
            note = data.note?.trim(),
            dateTime = data.dateTime,
            interest = data.interest,
            accountId = data.account?.id,
            convertedAmount = data.convertedAmount,
            loanRecordType = data.loanRecordType,
        ).toEntity()

        val isSaved = write { category ->
            val loan = checkNotNull(loanDao.findById(loanId)) { "The loan is gone" }
            loanRecordWriter.save(record)
            if (data.createLoanRecordTransaction) {
                writeTransaction(loan, record, existing = null, category = category)
            }
        }
        return record.id.takeIf { isSaved }
    }

    suspend fun record(edited: LoanRecord, hasTransaction: Boolean): Boolean {
        if (edited.amount <= 0) return false
        return write { category ->
            val stored = checkNotNull(loanRecordDao.findById(edited.id)) { "The record is gone" }
            val loan = checkNotNull(loanDao.findById(edited.loanId)) { "The loan is gone" }
            val record = edited.toEntity().copy(note = edited.note?.trim())
            loanRecordWriter.save(record)

            val existing = recordTransaction(record.id)
            if (hasTransaction) {
                writeTransaction(
                    loan = loan,
                    record = record,
                    existing = existing,
                    category = category,
                    isNoteChanged = stored.note != record.note,
                )
            } else {
                deleteTransaction(loan, existing)
            }
        }
    }

    private suspend fun write(block: suspend (NewCategory) -> Unit): Boolean = try {
        // Nothing in the database transaction may wait for the lock of the accounts or categories
        accountRepository.findAll()
        val found = core.findLoanCategory()
        val category = NewCategory(id = found ?: UUID.randomUUID())
        databaseTransaction.run { block(category) }
        if (found == null && category.isUsed) core.createLoanCategory(category.id)
        dataObserver.post(DataWriteEvent.TransactionsChange)
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Timber.e(e)
        false
    }

    /** Before the first open loan of its side that is due later, else behind all loans. */
    private suspend fun insert(loan: LoanEntity) {
        val loans = loanDao.findAll().sortedBy { it.orderNum }
        val records = loanRecordDao.findAll().groupBy { it.loanId }
        val base = currencyRepository.getBaseCurrency().code
        val due = loan.due(sum(loan, emptyList(), base))

        val later = loans.indexOfFirst { other ->
            other.type == loan.type &&
                sum(other, records[other.id].orEmpty(), base).let { sum ->
                    sum.rest.signum() != 0 && other.due(sum) > due
                }
        }

        val ordered = loans.toMutableList()
        ordered.add(later.takeIf { it >= 0 } ?: loans.size, loan)
        loanWriter.saveMany(ordered.mapIndexed { i, item -> item.copy(orderNum = i.toDouble()) })
    }

    /** Without a due date, or with nothing left to pay, a loan is due last of all. */
    private fun LoanEntity.due(sum: LoanSum): LocalDate {
        val month = dueMonth
        val day = dueDay
        if (month == null || day == null || sum.rest.signum() <= 0) return LocalDate.MAX
        return couponDate(month, day, sum.paidCoupons.coerceAtMost(sum.coupons.lastIndex))
    }

    private suspend fun sum(
        loan: LoanEntity,
        records: List<LoanRecordEntity>,
        base: String,
    ): LoanSum = loanSum(
        amount = loan.amount.toBigDecimal(),
        installments = loan.installments,
        steps = records.sortedBy { it.dateTime }.steps(),
        decimals = currencyDecimals(currencyOf(loan.accountId, base)),
    )

    private fun List<LoanRecordEntity>.steps(): List<LoanStep> = map {
        LoanStep(
            amount = (it.convertedAmount ?: it.amount).toBigDecimal(),
            isIncrease = it.loanRecordType == LoanRecordType.INCREASE,
            isInterest = it.interest,
        )
    }

    private suspend fun recordsOf(loanId: UUID): List<LoanRecordEntity> =
        loanRecordDao.findAllByLoanId(loanId).sortedBy { it.dateTime }

    private suspend fun currencyOf(accountId: UUID?, base: String): String =
        accountId?.let { accountDao.findById(it)?.currency } ?: base

    /** The amounts of the records stay, they are in the currencies of their accounts. */
    private suspend fun inNewCurrency(old: LoanEntity, new: LoanEntity): LoanEntity {
        val base = currencyRepository.getBaseCurrency().code
        val from = currencyOf(old.accountId, base)
        val to = currencyOf(new.accountId, base)
        if (from == to) return new

        val rate = checkNotNull(rate(base, from, to)) { "No exchange rate" }
        val decimals = currencyDecimals(to)
        val records = recordsOf(new.id)
        val moved = movedLoan(new.amount.toBigDecimal(), records.steps(), rate, decimals)
        loanRecordWriter.saveMany(
            records.zip(moved.records) { record, converted ->
                record.copy(convertedAmount = converted.toDouble())
            }
        )
        val amount = moved.amount.takeIf { it.signum() > 0 }
            ?: (new.amount.toBigDecimal() * rate).setScale(decimals, RoundingMode.HALF_UP)
                .max(BigDecimal.ONE.movePointLeft(decimals))
        return new.copy(amount = amount.toDouble())
    }

    /** What one [from] is in [to], null without a rate. */
    private suspend fun rate(base: String, from: String, to: String): BigDecimal? {
        suspend fun perBase(currency: String): BigDecimal? = if (currency == base) {
            BigDecimal.ONE
        } else {
            exchangeRatesDao.findByBaseCurrencyAndCurrency(base, currency)
                ?.rate?.takeIf { it > 0 }?.toBigDecimal()
        }

        val old = perBase(from)
        val new = perBase(to)
        return if (old != null && new != null) new.divide(old, MathContext.DECIMAL64) else null
    }

    /** Writes the transaction of the [loan], or of the [record]. Without an account there is none. */
    @Suppress("LongParameterList")
    private suspend fun writeTransaction(
        loan: LoanEntity,
        record: LoanRecordEntity?,
        existing: Transaction?,
        category: NewCategory,
        isNoteChanged: Boolean = false,
        isDateChanged: Boolean = false,
    ) {
        val account = (if (record == null) loan.accountId else record.accountId) ?: return
        checkNotNull(accountDao.findById(account)) { "The account is gone" }

        val note = if (record == null) loan.note else record.note
        // What the user wrote in the transaction stays as long as the note stays
        val written = existing?.description?.takeUnless { it.isBlank() || isNoteChanged }
        val loanTime = loan.dateTime?.let { with(timeConverter) { it.toUTC() } }

        core.updateAssociatedTransaction(
            createTransaction = true,
            loanRecordId = record?.id,
            loanId = loan.id,
            amount = record?.amount ?: loan.amount,
            loanType = loan.type,
            selectedAccountId = account,
            title = title(loan, record),
            categoryId = existing?.categoryId ?: category.use(),
            // A loan keeps the time of its transaction until its own date is changed
            time = record?.dateTime
                ?: existing?.dateTime?.takeUnless { isDateChanged }
                ?: loanTime,
            isLoanRecord = record != null,
            transaction = existing,
            loanRecordType = record?.loanRecordType ?: LoanRecordType.DECREASE,
            description = written ?: note?.takeUnless { it.isBlank() },
        )
    }

    private suspend fun deleteTransaction(loan: LoanEntity, existing: Transaction?) {
        if (existing == null) return
        core.updateAssociatedTransaction(
            createTransaction = false,
            loanRecordId = existing.loanRecordId,
            loanId = loan.id,
            amount = loan.amount,
            loanType = loan.type,
            selectedAccountId = existing.accountId,
            title = existing.title,
            isLoanRecord = existing.loanRecordId != null,
            transaction = existing,
            loanRecordType = LoanRecordType.DECREASE,
        )
    }

    private suspend fun recordTransaction(recordId: UUID): Transaction? =
        transactionDao.findLoanRecordTransaction(recordId)
            ?.takeUnless { it.isDeleted }
            ?.toLegacyDomain()

    /** After a new name or type. Account, amount and time of each transaction stay. */
    private suspend fun renameRecordTransactions(loan: LoanEntity, category: NewCategory) {
        recordsOf(loan.id).forEach { record ->
            val transaction = recordTransaction(record.id) ?: return@forEach
            core.updateAssociatedTransaction(
                createTransaction = true,
                loanRecordId = record.id,
                loanId = loan.id,
                amount = transaction.amount.toDouble(),
                loanType = loan.type,
                selectedAccountId = transaction.accountId,
                title = title(loan, record),
                categoryId = transaction.categoryId ?: category.use(),
                time = transaction.dateTime,
                isLoanRecord = true,
                transaction = transaction,
                loanRecordType = record.loanRecordType,
                description = transaction.description?.takeUnless { it.isBlank() } ?: record.note,
            )
        }
    }

    /** "Pinjemin Raka", "Bayar ke Mira" and so on. The [record] is saved already. */
    private suspend fun title(loan: LoanEntity, record: LoanRecordEntity?): String {
        val kind = if (record == null) {
            LoanStepKind.MORE
        } else {
            val records = recordsOf(loan.id)
            val base = currencyRepository.getBaseCurrency().code
            sum(loan, records, base).kinds[records.indexOfFirst { it.id == record.id }]
        }
        val isLent = loan.type == LoanType.LEND
        val title = when (kind) {
            LoanStepKind.MORE -> if (isLent) R.string.k3_loan_tx_lent else R.string.k3_loan_tx_borrowed
            LoanStepKind.PAYMENT ->
                if (isLent) R.string.k3_loan_tx_paid_me else R.string.k3_loan_tx_i_paid

            LoanStepKind.INTEREST ->
                if (isLent) R.string.k3_loan_tx_interest_from else R.string.k3_loan_tx_interest_to

            LoanStepKind.RETURN ->
                if (isLent) R.string.k3_loan_tx_return_to else R.string.k3_loan_tx_return_from
        }
        return context.getString(title, loan.name)
    }

    /** The category of new transactions, saved only when one of them needs it. */
    private class NewCategory(val id: UUID) {
        var isUsed = false
            private set

        fun use(): UUID {
            isUsed = true
            return id
        }
    }
}
