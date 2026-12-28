package com.ivy.reports

import androidx.compose.runtime.Immutable
import com.ivy.data.model.Expense
import com.ivy.data.model.Income
import com.ivy.data.model.PositiveValue
import com.ivy.data.model.Transaction
import com.ivy.data.model.Transfer
import com.ivy.data.model.getFromValue
import com.ivy.domain.money.MoneyContext
import com.ivy.ui.kit.KitSign
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

/** One row of a receipt, of a slip or of the PDF. */
@Suppress("DataClassTypedIDs") // the id that the kit and the pages have
@Immutable
data class ReportRow(
    val id: UUID,
    val day: LocalDate,
    val title: String?,
    val category: String?,
    val note: String?,
    val tags: ImmutableList<String>,
    val isTransfer: Boolean,
    val isIncome: Boolean,
    val account: UUID,
    val toAccount: UUID?,
    /** In [currency], negative for money that left when [sign] shows it. */
    val amount: Double,
    val currency: String,
    val sign: KitSign,
    /** What stands below the amount: the value in the base currency, or what arrives of a transfer. */
    val other: Double?,
    val otherCurrency: String,
    val otherSign: KitSign,
)

@Immutable
sealed interface ReportLine {
    data class MonthName(val month: YearMonth) : ReportLine
    data class Entry(val row: ReportRow, val showsDay: Boolean) : ReportLine
    data class DayTotal(val day: LocalDate, val amount: Double, val sign: KitSign) : ReportLine
}

/** What a report counts with: the rates, the accounts of its filter and whether transfers count. */
internal class ReportRules(
    val money: MoneyContext,
    /** Empty = all. */
    val accounts: Set<UUID>,
    val countsTransfers: Boolean,
) {
    fun inBase(value: PositiveValue): BigDecimal = money.toBase(value) ?: BigDecimal.ZERO

    fun dayOf(transaction: Transaction): LocalDate = money.dayOf(transaction.time)

    fun isCounted(account: UUID): Boolean = accounts.isEmpty() || account in accounts
}

/** The names that a row shows. */
class ReportNames(val categories: Map<UUID, String>, val tags: Map<UUID, String>)

/** Income and expenses in the base currency, and what moved between accounts. */
internal class ReportSums(val income: BigDecimal, val expenses: BigDecimal, val transferred: BigDecimal) {
    /** Amounts have signs only when there is money of both directions. */
    val isSigned: Boolean get() = income.signum() > 0 && expenses.signum() > 0
    val total: ReportTotal get() = reportTotal(income, expenses, transferred)
}

internal fun ReportRules.sums(transactions: List<Transaction>): ReportSums {
    var income = BigDecimal.ZERO
    var expenses = BigDecimal.ZERO
    var transferred = BigDecimal.ZERO
    transactions.forEach {
        when (it) {
            is Income -> income += inBase(it.value)
            is Expense -> expenses += inBase(it.value)
            is Transfer -> {
                // Each transfer once, although it can leave one account of the filter for another
                transferred += inBase(it.fromValue)
                if (countsTransfers && isCounted(it.fromAccount.value)) expenses += inBase(it.fromValue)
                if (countsTransfers && isCounted(it.toAccount.value)) income += inBase(it.toValue)
            }
        }
    }
    return ReportSums(income, expenses, transferred)
}

/** [transactions] from new to old, with the name of a month where it changes and a sum after a day of several. */
internal fun ReportRules.receipt(
    transactions: List<Transaction>,
    names: ReportNames,
    sums: ReportSums,
): ImmutableList<ReportLine> {
    if (transactions.isEmpty()) return persistentListOf()
    val lines = mutableListOf<ReportLine>()
    var month: YearMonth? = null
    transactions.groupBy(::dayOf).forEach { (day, ofDay) ->
        val next = YearMonth.from(day)
        if (month != null && next != month) lines += ReportLine.MonthName(next)
        month = next
        ofDay.forEachIndexed { index, transaction ->
            lines += ReportLine.Entry(row(transaction, names, sums.isSigned), showsDay = index == 0)
        }
        dayTotal(ofDay, sums.isSigned)?.let {
            lines += ReportLine.DayTotal(day, it.toDouble(), if (sums.isSigned) KitSign.Both else KitSign.None)
        }
    }
    return lines.toImmutableList()
}

/**
 * The rows of Telat or Berikutnya, from old to new. [namesFirstMonth]: the period has several months,
 * so also the first row says its month when that is not the current one.
 */
internal fun ReportRules.slip(
    transactions: List<Transaction>,
    names: ReportNames,
    namesFirstMonth: Boolean,
): ImmutableList<ReportLine> {
    val isSigned = sums(transactions).isSigned
    val lines = mutableListOf<ReportLine>()
    var month: YearMonth? = YearMonth.from(money.today).takeIf { namesFirstMonth }
    var day: LocalDate? = null
    transactions.forEach {
        val next = dayOf(it)
        val nextMonth = YearMonth.from(next)
        if (month != null && nextMonth != month) lines += ReportLine.MonthName(nextMonth)
        month = nextMonth
        val row = row(it, names, isSigned).copy(note = null, tags = persistentListOf())
        lines += ReportLine.Entry(row, showsDay = next != day)
        day = next
    }
    return lines.toImmutableList()
}

/** In minus out of one day, without transfers. Null for a day with less than two such rows. */
private fun ReportRules.dayTotal(ofDay: List<Transaction>, isSigned: Boolean): BigDecimal? {
    val own = ofDay.filterNot { it is Transfer }
    if (own.size < 2) return null
    val total = own.sumOf {
        val amount = inBase(it.getFromValue())
        if (it is Income) amount else amount.negate()
    }
    return if (isSigned) total else total.abs()
}

/** 1 came in, -1 went out, 0 = the row has no sign. */
private fun ReportRules.direction(transaction: Transaction, isSigned: Boolean): Int = when {
    !isSigned -> 0
    transaction is Income -> 1
    transaction is Expense -> -1
    transaction is Transfer && countsTransfers ->
        // Without a sign while both sides are in the report
        (if (isCounted(transaction.toAccount.value)) 1 else 0) -
            (if (isCounted(transaction.fromAccount.value)) 1 else 0)

    else -> 0
}

internal fun ReportRules.row(transaction: Transaction, names: ReportNames, isSigned: Boolean): ReportRow {
    val value = transaction.getFromValue()
    val direction = direction(transaction, isSigned)
    val sign = if (direction == 0) KitSign.None else KitSign.Both
    fun signed(amount: Double): Double = if (direction < 0) -amount else amount

    val arrives = (transaction as? Transfer)?.toValue?.takeIf { it.asset != value.asset }
    val converted = if (arrives == null && value.asset != money.base) money.toBase(value) else null

    return ReportRow(
        id = transaction.id.value,
        day = dayOf(transaction),
        title = transaction.title?.value?.takeIf { it.isNotBlank() },
        category = transaction.category?.value?.let(names.categories::get),
        note = transaction.description?.value?.takeIf { it.isNotBlank() },
        tags = transaction.tags.mapNotNull { names.tags[it.value] }.toImmutableList(),
        isTransfer = transaction is Transfer,
        isIncome = transaction is Income,
        account = when (transaction) {
            is Income -> transaction.account.value
            is Expense -> transaction.account.value
            is Transfer -> transaction.fromAccount.value
        },
        toAccount = (transaction as? Transfer)?.toAccount?.value,
        amount = signed(value.amount.value),
        currency = value.asset.code,
        sign = sign,
        other = arrives?.amount?.value ?: converted?.let { signed(it.toDouble()) },
        otherCurrency = (arrives?.asset ?: money.base).code,
        otherSign = if (arrives != null) KitSign.None else sign,
    )
}
