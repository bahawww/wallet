package com.ivy.reports

import com.ivy.base.di.AppCoroutineScope
import com.ivy.base.threading.DispatchersProvider
import com.ivy.base.time.TimeProvider
import com.ivy.data.model.AccountId
import com.ivy.data.model.Expense
import com.ivy.data.model.Income
import com.ivy.data.model.PositiveValue
import com.ivy.data.model.Transaction
import com.ivy.data.model.Transfer
import com.ivy.data.model.getFromAccount
import com.ivy.data.model.getFromValue
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.model.primitive.PositiveDouble
import com.ivy.domain.money.MoneyContext
import com.ivy.domain.money.currencyDecimals
import com.ivy.legacy.domain.undo.BillsUseCase
import com.ivy.legacy.domain.undo.UndoToken
import com.ivy.legacy.domain.undo.UndoUseCase
import com.ivy.legacy.ui.kit.toBill
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.math.MathContext
import java.math.RoundingMode
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject

/** Records or skips planned payments of the slips. */
class ReportBills @Inject constructor(
    private val billsUseCase: BillsUseCase,
    private val undoUseCase: UndoUseCase,
    private val timeProvider: TimeProvider,
    private val dispatchers: DispatchersProvider,
    @AppCoroutineScope private val scope: CoroutineScope,
) {
    fun pay(draft: BillDraft, onResult: (WriteResult) -> Unit): Unit = write(onResult) {
        billsUseCase.pay(draft.bill.id) { it.changedBy(draft, timeProvider.getZoneId()) }
    }

    fun skip(ids: List<UUID>, onResult: (WriteResult) -> Unit): Unit =
        write(onResult) { billsUseCase.skip(ids) }

    /** In the scope of the app: it is saved and can be undone also after this screen is gone. */
    private fun write(onResult: (WriteResult) -> Unit, change: suspend () -> UndoToken?) {
        scope.launch {
            val result = try {
                val token = change()
                WriteResult.Done(token?.let(::undoOf))
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                Timber.e(e)
                WriteResult.Failed { write(onResult, change) }
            }
            withContext(dispatchers.main) { onResult(result) }
        }
    }

    private fun undoOf(token: UndoToken): (onFailed: () -> Unit) -> Unit = { onFailed ->
        undoUseCase.launch(token, onFailed)
    }
}

/** The sheet of the planned payment [id] as it was planned. */
internal fun ReportData.billDraft(id: UUID, zone: ZoneId): BillDraft? {
    val transaction = transactions.find { it.id.value == id } ?: return null
    val value = transaction.getFromValue()
    val bill = transaction.toBill(
        every = transaction.metadata.recurringRuleId?.let(intervals::get),
        accounts = accountsById,
        categories = categoriesById,
        zone = zone,
        converted = money.toBase(value)?.toDouble()?.takeIf { value.asset != money.base },
    )
    return BillDraft(
        bill = bill,
        accountId = transaction.getFromAccount().value,
        time = null,
        note = transaction.description?.value,
    )
}

/** With another amount, in the currency that the draft has. */
internal fun BillDraft.withAmount(amount: Double, money: MoneyContext): BillDraft {
    val asset = AssetCode.unsafe(bill.currency)
    val converted = money.toBase(value(amount, asset))?.toDouble()?.takeIf { asset != money.base }
    return copy(bill = bill.copy(amount = amount, converted = converted))
}

/** Another currency: the amount at the rate of today. Null without a rate, the account stays then. */
internal fun BillDraft.withAccount(account: com.ivy.data.model.Account, money: MoneyContext): BillDraft? {
    val amount = money.inCurrency(bill.amount, AssetCode.unsafe(bill.currency), account.asset) ?: return null
    val moved = copy(
        accountId = account.id.value,
        bill = bill.copy(currency = account.asset.code, account = account.name.value),
    )
    return moved.withAmount(amount, money)
}

private fun MoneyContext.inCurrency(amount: Double, from: AssetCode, to: AssetCode): Double? {
    if (from == to) return amount
    val inBase = toBase(value(amount, from))
    val one = toBase(value(1.0, to))
    return if (inBase == null || one == null) {
        null
    } else {
        inBase.divide(one, MathContext.DECIMAL64)
            .setScale(currencyDecimals(to.code), RoundingMode.HALF_UP)
            .toDouble()
    }
}

private fun value(amount: Double, asset: AssetCode): PositiveValue =
    PositiveValue(PositiveDouble.unsafe(amount), asset)

private fun Transaction.changedBy(draft: BillDraft, zone: ZoneId): Transaction {
    val account = draft.accountId?.let(::AccountId)
    val changed = value(draft.bill.amount, AssetCode.unsafe(draft.bill.currency))
    val note = draft.note?.let { NotBlankTrimmedString.from(it).getOrNull() }
    val date = draft.time?.atZone(zone)?.toInstant() ?: time
    return when (this) {
        is Income -> copy(value = changed, account = account ?: this.account, description = note, time = date)
        is Expense -> copy(value = changed, account = account ?: this.account, description = note, time = date)
        is Transfer -> copy(
            fromValue = changed,
            // In the same currency the other side gets as much
            toValue = if (toValue.asset == fromValue.asset) changed else toValue,
            fromAccount = account ?: fromAccount,
            description = note,
            time = date,
        )
    }
}
