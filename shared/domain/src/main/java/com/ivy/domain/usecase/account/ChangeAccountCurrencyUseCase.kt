package com.ivy.domain.usecase.account

import com.ivy.base.model.LoanRecordType
import com.ivy.base.model.TransactionType
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.db.DatabaseTransaction
import com.ivy.data.db.dao.read.AccountDao
import com.ivy.data.db.dao.read.LoanDao
import com.ivy.data.db.dao.read.LoanRecordDao
import com.ivy.data.db.dao.read.PlannedPaymentRuleDao
import com.ivy.data.db.dao.read.SavingsGoalDao
import com.ivy.data.db.dao.read.TransactionDao
import com.ivy.data.db.dao.read.TransactionTemplateDao
import com.ivy.data.db.dao.write.WriteAccountDao
import com.ivy.data.db.dao.write.WriteLoanDao
import com.ivy.data.db.dao.write.WriteLoanRecordDao
import com.ivy.data.db.dao.write.WritePlannedPaymentRuleDao
import com.ivy.data.db.dao.write.WriteSavingsGoalDao
import com.ivy.data.db.dao.write.WriteTransactionDao
import com.ivy.data.db.dao.write.WriteTransactionTemplateDao
import com.ivy.data.db.entity.LoanEntity
import com.ivy.data.db.entity.LoanRecordEntity
import com.ivy.data.db.entity.TransactionEntity
import com.ivy.data.db.entity.TransactionTemplateEntity
import com.ivy.data.model.Account
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CurrencyRepository
import com.ivy.domain.money.LoanStep
import com.ivy.domain.money.currencyDecimals
import com.ivy.domain.money.movedLoan
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.UUID
import javax.inject.Inject

/**
 * Changes the currency of an account. With a rate every amount in the currency of the account is
 * converted exactly once, all in one database transaction: all of it or nothing.
 */
@Suppress("LongParameterList", "TooManyFunctions")
class ChangeAccountCurrencyUseCase @Inject constructor(
    private val databaseTransaction: DatabaseTransaction,
    private val accountDao: AccountDao,
    private val accountWriter: WriteAccountDao,
    private val accountRepository: AccountRepository,
    private val currencyRepository: CurrencyRepository,
    private val transactionDao: TransactionDao,
    private val transactionWriter: WriteTransactionDao,
    private val ruleDao: PlannedPaymentRuleDao,
    private val ruleWriter: WritePlannedPaymentRuleDao,
    private val templateDao: TransactionTemplateDao,
    private val templateWriter: WriteTransactionTemplateDao,
    private val goalDao: SavingsGoalDao,
    private val goalWriter: WriteSavingsGoalDao,
    private val loanDao: LoanDao,
    private val loanWriter: WriteLoanDao,
    private val loanRecordDao: LoanRecordDao,
    private val loanRecordWriter: WriteLoanRecordDao,
    private val openingBalance: OpeningBalanceUseCase,
    private val dataObserver: DataObserver,
) {
    /**
     * [account] as it is stored, with the old currency. Only the currency is saved: call this before
     * the new currency is written in any other way, or nothing is converted.
     *
     * [rate] is what one of the old currency is in the [new] one, null without a rate: then only the
     * code changes. [balance] is what the account has afterwards, [title] that of an opening balance.
     */
    suspend operator fun invoke(
        account: Account,
        new: AssetCode,
        rate: BigDecimal?,
        balance: BigDecimal,
        title: NotBlankTrimmedString,
    ) {
        require(rate == null || rate.signum() > 0)
        val base = currencyRepository.getBaseCurrency()
        // Nothing in the database transaction may wait for the lock of the accounts
        accountRepository.findAll()
        var isChanged = false
        try {
            databaseTransaction.run {
                val stored = accountDao.findById(account.id.value) ?: return@run
                val old = stored.currency?.let(AssetCode::from)?.getOrNull() ?: base
                check(old == account.asset || old == new) { "The currency changed in between" }
                // Already new: the second tap of a double tap must not convert again
                if (old != new && rate != null) {
                    convertAll(account.id.value, Exchange(rate, currencyDecimals(new.code)), base)
                }
                openingBalance.write(account.copy(asset = new), balance, title)
                accountWriter.save(stored.copy(currency = new.code))
                isChanged = true
            }
        } finally {
            withContext(NonCancellable) { accountRepository.invalidateMemo() }
        }
        if (!isChanged) return
        openingBalance.markFilled(account.id)
        dataObserver.post(DataWriteEvent.AllDataChange)
        dataObserver.post(DataWriteEvent.TransactionsChange)
    }

    /** Every table is read once and every row written once. */
    private suspend fun convertAll(account: UUID, exchange: Exchange, base: AssetCode) {
        val loans = loanDao.findAll().filter { it.accountId == account }
        val records = loanRecordDao.findAll()
        val movedLoans = loans.associateWith { move(it, records, exchange) }

        saveLoans(movedLoans, account, records, exchange)
        convertTransactions(account, exchange, movedLoans.mapKeys { it.key.id })
        convertRules(account, exchange)
        convertTemplates(account, exchange, base)
        convertGoals(account, exchange)
    }

    private fun move(loan: LoanEntity, all: List<LoanRecordEntity>, exchange: Exchange): Moved {
        val records = all.filter { it.loanId == loan.id }.sortedBy { it.dateTime }
        val moved = movedLoan(
            amount = loan.amount.toBigDecimal(),
            steps = records.map {
                LoanStep(
                    amount = (it.convertedAmount ?: it.amount).toBigDecimal(),
                    isIncrease = it.loanRecordType == LoanRecordType.INCREASE,
                    isInterest = it.interest,
                )
            },
            rate = exchange.rate,
            decimals = exchange.decimals,
        )
        return Moved(
            amount = moved.amount.toDouble().takeIf { it > 0 } ?: exchange.amount(loan.amount),
            records = records.zip(moved.records) { record, amount -> record.id to amount.toDouble() }
                .toMap(),
        )
    }

    private suspend fun saveLoans(
        movedLoans: Map<LoanEntity, Moved>,
        account: UUID,
        records: List<LoanRecordEntity>,
        exchange: Exchange,
    ) {
        loanWriter.saveMany(
            movedLoans.map { (loan, moved) -> loan.copy(amount = moved.amount) }
        )
        val inLoanCurrency = movedLoans.values.flatMap { it.records.toList() }.toMap()
        loanRecordWriter.saveMany(
            records.filter { it.accountId == account || it.id in inLoanCurrency }.map { record ->
                val isPaidFromHere = record.accountId == account
                record.copy(
                    amount = if (isPaidFromHere) exchange.amount(record.amount) else record.amount,
                    // What is left of a loan elsewhere must not change: keep what was paid to it
                    convertedAmount = inLoanCurrency[record.id]
                        ?: record.convertedAmount
                        ?: record.amount,
                )
            }
        )
    }

    private suspend fun convertTransactions(
        account: UUID,
        exchange: Exchange,
        movedLoans: Map<UUID, Moved>,
    ) {
        fun TransactionEntity.isFrom() = accountId == account
        fun TransactionEntity.isTo() =
            type == TransactionType.TRANSFER && toAccountId == account

        transactionWriter.saveMany(
            transactionDao.findAll().filter { it.isFrom() || it.isTo() }.map { row ->
                // The first transaction of a loan holds its amount
                val loanAmount = row.loanId.takeIf { row.loanRecordId == null }
                    ?.let(movedLoans::get)?.amount
                // A transfer without it arrives as it left
                val received = if (row.type == TransactionType.TRANSFER) {
                    row.toAmount?.takeIf { it > 0 } ?: row.amount
                } else {
                    row.toAmount
                }
                row.copy(
                    amount = if (row.isFrom()) loanAmount ?: exchange.amount(row.amount) else row.amount,
                    toAmount = if (row.isTo()) received?.let(exchange::amount) else received,
                )
            }
        )
    }

    private suspend fun convertRules(account: UUID, exchange: Exchange) {
        // A stopped rule can be resumed, so it is converted too
        val rules = (ruleDao.findAll() + ruleDao.findStopped())
            .distinctBy { it.id }
            .filter { it.accountId == account }
        ruleWriter.saveMany(rules.map { it.copy(amount = exchange.amount(it.amount)) })
    }

    private suspend fun convertTemplates(account: UUID, exchange: Exchange, base: AssetCode) {
        // The account still has its old currency here
        val currencies = accountDao.findAll().associate { it.id to (it.currency ?: base.code) }

        fun TransactionTemplateEntity.isFrom() = accountId == account
        fun TransactionTemplateEntity.isTo() =
            type == TransactionType.TRANSFER && toAccountId == account

        templateWriter.saveMany(
            templateDao.findAll().filter { it.isFrom() || it.isTo() }.map { template ->
                // A template without an amount stays without one. Between two currencies nobody said
                // what arrives: it stays unknown, and such a template is not recorded.
                val isOneCurrency = template.type == TransactionType.TRANSFER &&
                    currencies[template.accountId] == currencies[template.toAccountId]
                val received = template.toAmount
                    ?: template.amount.takeIf { isOneCurrency && it > 0 }
                template.copy(
                    amount = if (template.isFrom()) exchange.amount(template.amount) else template.amount,
                    toAmount = if (template.isTo()) received?.let(exchange::amount) else received,
                )
            }
        )
    }

    private suspend fun convertGoals(account: UUID, exchange: Exchange) {
        goalWriter.saveMany(
            goalDao.findAll().filter { it.accountId == account }.map { goal ->
                goal.copy(
                    amount = exchange.amount(goal.amount),
                    saved = goal.saved?.let(exchange::amount),
                )
            }
        )
    }
}

private class Exchange(val rate: BigDecimal, val decimals: Int) {
    /** An amount of zero is no transaction: what was there keeps at least the smallest one. */
    fun amount(old: Double): Double {
        val exact = old.toBigDecimal() * rate
        val rounded = exact.setScale(decimals, RoundingMode.HALF_UP)
        return if (rounded.signum() == 0 && exact.signum() != 0) {
            BigDecimal.ONE.movePointLeft(decimals).toDouble()
        } else {
            rounded.toDouble()
        }
    }
}

/** A loan in the new currency, and the new `convertedAmount` of its records. */
private class Moved(val amount: Double, val records: Map<UUID, Double>)
