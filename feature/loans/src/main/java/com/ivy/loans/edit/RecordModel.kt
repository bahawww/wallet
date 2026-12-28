package com.ivy.loans.edit

import androidx.compose.runtime.Immutable
import com.ivy.base.model.LoanRecordType
import com.ivy.domain.money.LoanStep
import com.ivy.domain.money.LoanStepKind
import com.ivy.domain.money.LoanSum
import com.ivy.domain.money.currencyDecimals
import com.ivy.domain.money.loanSum
import com.ivy.domain.money.movedLoan
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.datamodel.Loan
import com.ivy.legacy.datamodel.LoanRecord
import com.ivy.loans.loanSumOf
import com.ivy.loans.nextCouponRest
import com.ivy.loans.step
import com.ivy.loans.steps
import kotlinx.collections.immutable.ImmutableList
import java.io.Serializable
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDateTime
import java.util.UUID

/** What "Catat" needs of the saved loan. [edited] = the record that is edited, [isInitial] = "Edit pinjaman". */
@Immutable
@Suppress("DataClassTypedIDs") // the ids of the pages
data class RecordState(
    val loan: Loan,
    val records: ImmutableList<LoanRecord>,
    val edited: LoanRecord?,
    val isInitial: Boolean,
    val accounts: ImmutableList<Account>,
    val defaultAccountId: UUID?,
    val rates: LoanRates,
    /** The edited record or loan has a transaction. */
    val hasTransaction: Boolean,
)

/** What the user changed. Null = as it came. */
@Suppress("DataClassTypedIDs") // the ids of the pages
data class RecordDraft(
    val isMore: Boolean?,
    val accountId: UUID?,
    val rate: BigDecimal?,
    val dateTime: LocalDateTime?,
    val note: String?,
    val affectsBalance: Boolean?,
    val isInterest: Boolean?,
    /** A number that was set by another account. The keys start again with [epoch]. */
    val amount: Double?,
    val epoch: Int,
) : Serializable {
    companion object {
        private const val serialVersionUID = 1L
    }
}

internal val UntouchedRecord = RecordDraft(null, null, null, null, null, null, null, null, 0)

internal fun BigDecimal.toAmount(): Double = stripTrailingZeros().toDouble()

/** All that follows from the saved loan and the draft, without the typed number. */
internal class RecordCalc(private val state: RecordState, private val draft: RecordDraft) {
    private val loan = state.loan
    private val edited = state.edited
    private val rates = state.rates

    private fun currencyOf(accountId: UUID?): String? =
        state.accounts.firstOrNull { it.id == accountId }?.currency

    val loanCurrency: String = currencyOf(loan.accountId) ?: rates.base
    private val others = state.records.filter { it.id != edited?.id }
    private val before: LoanSum = loanSumOf(loan, others, loanCurrency)

    private val editedKind: LoanStepKind? = edited?.let { record ->
        val all = state.records.sortedBy { it.dateTime }
        loanSumOf(loan, all, loanCurrency).kinds[all.indexOfFirst { it.id == record.id }]
    }

    /** False = "Balikin" or "Edit pinjaman": there is nothing to choose. */
    val hasSegment: Boolean = !state.isInitial &&
        if (editedKind != null) editedKind != LoanStepKind.RETURN else before.rest.signum() >= 0

    private val isMoreAtFirst =
        if (editedKind != null) editedKind == LoanStepKind.MORE else before.rest.signum() == 0
    val isMore: Boolean = draft.isMore ?: isMoreAtFirst

    private val accountAtFirst: UUID? = when {
        state.isInitial -> loan.accountId
        edited != null -> edited.accountId
        else -> loan.accountId?.takeIf { currencyOf(it) != null } ?: state.defaultAccountId
    }
    val accountId: UUID? = draft.accountId ?: accountAtFirst
    val account: Account? = state.accounts.firstOrNull { it.id == accountId }
    val currency: String = account?.currency ?: loanCurrency
    val decimals: Int = currencyDecimals(currency)
    private val loanDecimals = currencyDecimals(loanCurrency)

    val isForeign: Boolean = currency != loanCurrency
    val showsRate: Boolean = isForeign && !state.isInitial
    val ratedCurrency: String = rateCurrency(currency, loanCurrency, rates.base)

    private val storedRate: BigDecimal? = edited?.takeIf { isForeign && accountId == it.accountId }?.let {
        val converted = it.convertedAmount ?: return@let null
        savedRate(it.amount.toBigDecimal(), converted.toBigDecimal(), currency, loanCurrency, rates)
    }
    private val manual: BigDecimal? = draft.rate ?: storedRate
    val rate: BigDecimal? = manual ?: rates.valueOf(ratedCurrency)
    val rateToday: BigDecimal? = rates.valueOf(ratedCurrency)
    private val exchange: Exchange? = if (isForeign) exchangeOf(currency, loanCurrency, rates, manual) else null

    /** True when the record can be saved in the currency of the loan. */
    val hasRate: Boolean = !showsRate || exchange != null

    val isInterest: Boolean = hasSegment && !isMore && (draft.isInterest ?: (edited?.interest == true))
    private val isIncrease: Boolean = !hasSegment || isMore

    /** The number before anything is typed, in the currency of the account. */
    val suggestion: Double = draft.amount ?: when {
        edited != null -> edited.amount
        state.isInitial -> loan.amount
        else -> suggestionOfNew()
    }

    private fun suggestionOfNew(): Double {
        val open = when {
            before.rest.signum() < 0 -> before.rest.negate()
            isMore -> BigDecimal.ZERO
            else -> nextCouponRest(loan, before)
        }
        val value = if (isForeign) exchange?.let { inAccountCurrency(open, it, decimals) } else open
        return value?.toAmount() ?: 0.0
    }

    /** [typed] in the currency of the loan; null without a rate. */
    fun inLoan(typed: Double): BigDecimal? {
        val amount = typed.toBigDecimal()
        if (!isForeign) return amount
        val snaps = listOfNotNull(
            before.rest.takeIf { it.signum() > 0 },
            nextCouponRest(loan, before).takeIf { it.signum() > 0 },
            edited?.let { (it.convertedAmount ?: it.amount).toBigDecimal() },
        )
        return exchange?.let { inLoanCurrency(amount, it, loanDecimals, snaps) }
    }

    /** The `convertedAmount` to save: an untouched record keeps what it had. */
    fun convertedToSave(typed: Double): Double? {
        val isUntouched = edited != null && typed == edited.amount &&
            accountId == edited.accountId && draft.rate == null
        return when {
            isUntouched -> edited?.convertedAmount
            isForeign -> inLoan(typed)?.toDouble()
            else -> null
        }
    }

    /** What one of the old currency of the loan is in that of the account, for "Edit pinjaman". */
    private val moveRate: BigDecimal? = exchangeOf(currency, loanCurrency, rates, null)
        ?.let { it.loan.divide(it.account, MathContext.DECIMAL64) }
    val isMoved: Boolean = state.isInitial && isForeign && moveRate != null

    private fun movedSteps(): List<LoanStep> {
        val steps = state.records.steps()
        if (!isMoved) return steps
        val moved = movedLoan(BigDecimal.ZERO, steps, checkNotNull(moveRate), decimals).records
        return steps.zip(moved) { step, amount -> step.copy(amount = amount) }
    }

    /** The loan amount to save: the save moves it from the old currency itself. */
    fun loanAmountToSave(typed: Double): Double =
        if (isMoved) {
            beforeMove(typed.toBigDecimal(), state.records.steps(), checkNotNull(moveRate), decimals).toDouble()
        } else {
            typed
        }

    /** What is left after the save, in [restCurrency]. [at] = the time of the record. */
    @Suppress("ReturnCount")
    fun rest(typed: Double?, at: Instant): BigDecimal {
        if (state.isInitial) {
            val amount = typed?.toBigDecimal() ?: BigDecimal.ZERO
            return loanSum(amount, loan.installments, movedSteps(), decimals).rest
        }
        val value = typed?.takeIf { it > 0 }?.let(::inLoan) ?: return before.rest
        val step = LoanStep(value, isIncrease, isInterest)
        val timed = others.map { it.dateTime to it.step() } + (at to step)
        val steps = timed.sortedBy { it.first }.map { it.second }
        return loanSum(loan.amount.toBigDecimal(), loan.installments, steps, loanDecimals).rest
    }

    val restCurrency: String = if (state.isInitial) currency else loanCurrency

    val recordType: LoanRecordType =
        if (isIncrease) LoanRecordType.INCREASE else LoanRecordType.DECREASE

    val kind: LoanStepKind = editedKind ?: LoanStepKind.PAYMENT

    /**
     * Another account with another currency: the number and what is left in both, for the popup "Pindah".
     * Null = the account is taken without a question, or there is no rate.
     */
    fun moveTo(accountId: UUID, typed: Double): Move? {
        val to = currencyOf(accountId) ?: loanCurrency
        if (to == currency) return null
        val next = RecordCalc(state, draft.copy(accountId = accountId, rate = null))
        return if (state.isInitial) moveLoan(next, typed) else moveRecord(next, typed)
    }

    private fun moveRecord(next: RecordCalc, typed: Double): Move? {
        val value = inLoan(typed)
        val exchange = if (next.isForeign) next.exchange else null
        if (value == null || next.isForeign && exchange == null) return null
        val amount = exchange?.let { inAccountCurrency(value, it, next.decimals) } ?: value
        return Move(typed.toBigDecimal(), amount, amount.toAmount())
    }

    private fun moveLoan(next: RecordCalc, typed: Double): Move? {
        val stored = loanAmountToSave(typed).toBigDecimal().setScale(loanDecimals, RoundingMode.HALF_UP)
        val rate = next.moveRate
        if (next.isForeign && rate == null) return null
        val amount = if (next.isForeign) {
            movedLoan(stored, state.records.steps(), checkNotNull(rate), next.decimals).amount
        } else {
            stored
        }
        val restNow = rest(typed, Instant.EPOCH)
        val restNext = next.copyWith(amount.toAmount()).rest(amount.toAmount(), Instant.EPOCH)
        return Move(restNow, restNext, amount.toAmount())
    }

    private fun copyWith(amount: Double): RecordCalc =
        RecordCalc(state, draft.copy(accountId = accountId, amount = amount))

    /** The rate that is missing when the account of [accountId] can't be taken. */
    fun missingRate(accountId: UUID): String? {
        val to = currencyOf(accountId) ?: loanCurrency
        return listOf(to, loanCurrency).firstOrNull { to != loanCurrency && rates.valueOf(it) == null }
    }
}

/** [from] and [to] are what the popup writes, [amount] is the new number of the form. */
internal class Move(val from: BigDecimal, val to: BigDecimal, val amount: Double)
