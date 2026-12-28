package com.ivy.transaction

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.res.stringResource
import com.ivy.base.model.TransactionType
import com.ivy.legacy.datamodel.Account
import com.ivy.navigation.EditAccountScreen
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.Navigation
import com.ivy.navigation.Picked
import com.ivy.navigation.Screen
import com.ivy.navigation.navigation
import com.ivy.ui.R
import com.ivy.ui.kit.component.rememberDraftGuard
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.LocalKitOverlay
import com.ivy.ui.kit.model.KitEntry
import com.ivy.ui.motion.isScreenCurrent
import java.util.UUID
import kotlinx.coroutines.flow.filterNotNull

/** The numbers of the form, in the currency of the source account. */
internal data class EntryNumbers(
    val value: Double,
    val from: Account?,
    val to: Account?,
    /** Only of a transfer between two currencies. */
    val quote: RateQuote?,
    /** What the destination of such a transfer gets, null without a rate or an amount. */
    val received: Double?,
    /** Below zero: what stays on the source account. */
    val left: Double?,
)

internal fun entryNumbers(
    state: EditTransactionViewState?,
    type: TransactionType,
    value: Double,
): EntryNumbers {
    val from = state?.account
    val to = state?.toAccount?.takeIf { type == TransactionType.TRANSFER }
    val base = state?.baseCurrency.orEmpty()
    val fromCurrency = from?.currency ?: base
    val toCurrency = to?.currency ?: base
    val rate = state?.customExchangeRateState?.takeIf { it.showCard }?.exchangeRate ?: 0.0
    val isForeign = to != null && fromCurrency != toCurrency
    val fee = state?.fee?.takeIf { type != TransactionType.INCOME } ?: 0.0
    val balance = from?.let { state.entry.balances?.get(it.id) }
    return EntryNumbers(
        value = value,
        from = from,
        to = to,
        quote = quoteOf(fromCurrency, toCurrency, base, rate).takeIf { isForeign },
        received = convertedTo(value, rate, toCurrency).takeIf { isForeign && rate > 0 && value > 0 },
        left = leftAfter(balance, value, fee).takeIf { type != TransactionType.INCOME },
    )
}

/** What the form does that is more than one event. */
internal class NewEntryActions(
    private val nav: Navigation,
    private val entry: KitEntry,
    val form: NewEntryForm,
    val numbers: EntryNumbers,
    private val type: TransactionType,
    private val isLoaded: Boolean,
    val onEvent: (EditTransactionViewEvent) -> Unit,
) {
    fun open(target: Screen) {
        form.isAway = true
        form.close()
        nav.navigateTo(target)
    }

    fun addAccount(side: AccountSide) {
        form.side = side
        open(EditAccountScreen(accountId = null))
    }

    /** Choosing an account or a category keeps the keypad only while there is no amount. */
    fun lowerForChoice() {
        if (numbers.value != 0.0) form.keypad.isUp = false
    }

    /** False: the page shows what is missing. */
    private fun hasAmountAndRate(): Boolean {
        val isRateMissing = numbers.quote != null && numbers.quote.value == null
        return when {
            numbers.value == 0.0 -> {
                form.missing.ask(MissingAmount)
                form.keypad.isUp = true
                false
            }

            isRateMissing -> {
                form.missing.ask(MissingRate)
                form.keypad.isUp = false
                false
            }

            else -> true
        }
    }

    fun save(onSaved: () -> Unit, onFailed: () -> Unit) {
        // "Pakai" of the calculator comes first
        if (!isLoaded || entry.isCalculating) return
        val isTransfer = type == TransactionType.TRANSFER
        when {
            numbers.value == 0.0 -> hasAmountAndRate()
            numbers.from == null -> addAccount(AccountSide.Source)
            isTransfer && numbers.to == null -> addAccount(AccountSide.Destination)
            hasAmountAndRate() -> {
                onEvent(EditTransactionViewEvent.OnAmountChanged(numbers.value))
                onEvent(EditTransactionViewEvent.SaveEntry(onSaved, onFailed))
            }
        }
    }

    fun saveTemplate(onResult: (TemplateResult) -> Unit) {
        form.close()
        if (!hasAmountAndRate()) return
        onEvent(EditTransactionViewEvent.OnAmountChanged(numbers.value))
        onEvent(EditTransactionViewEvent.SaveAsTemplate(numbers.value, onResult))
    }
}

/**
 * A new transaction (layar/transaksi-baru.md). Nothing of it is saved before "Simpan".
 *
 * @param type and the number of [entry] can be changed while the entry still loads.
 * @param state null while the entry loads.
 */
@Composable
internal fun NewEntry(
    screen: EditTransactionScreen,
    state: EditTransactionViewState?,
    type: TransactionType,
    entry: KitEntry,
    onEvent: (EditTransactionViewEvent) -> Unit,
    form: NewEntryForm = rememberNewEntryForm(),
) {
    val nav = navigation()
    val value = entry.value ?: state?.amount ?: 0.0
    val actions = NewEntryActions(
        nav = nav,
        entry = entry,
        form = form,
        numbers = entryNumbers(state, type, value),
        type = type,
        isLoaded = state != null,
        onEvent = onEvent
    )
    EntryEffects(entry = entry, state = state, actions = actions)

    val isChanged = state?.hasUnsavedInput ?: (entry.isTouched && value != 0.0)
    val guard = rememberDraftGuard(
        // A screen that closes must not take the back press of the one below
        isChanged = isChanged && nav.currentScreen == screen,
        onLeave = nav::leaveEntry,
        title = stringResource(R.string.k3_common_draft_title_transaction),
        isAsking = form.isAsking
    )
    val onSave = rememberSave(actions)
    NewEntryPage(
        state = state,
        type = type,
        entry = entry,
        actions = actions,
        onBack = guard::leave,
        onSave = onSave
    )
    if (state != null) {
        NewEntrySheets(state = state, type = type, actions = actions)
    }
}

/** Saves, and says how it went. */
@Composable
private fun rememberSave(actions: NewEntryActions): () -> Unit {
    val overlay = LocalKitOverlay.current
    val saved = stringResource(R.string.k3_common_saved)
    val failed = stringResource(R.string.k3_common_not_saved)
    val retry = stringResource(R.string.k3_common_retry)
    val latest by rememberUpdatedState(actions)
    return remember(overlay, saved, failed, retry) {
        object : () -> Unit {
            override fun invoke() {
                latest.save(
                    onSaved = { overlay.show(KitToast(saved)) },
                    onFailed = { overlay.show(KitToast(failed, retry, isError = true) { invoke() }) }
                )
            }
        }
    }
}

@Composable
private fun EntryEffects(
    entry: KitEntry,
    state: EditTransactionViewState?,
    actions: NewEntryActions,
) {
    val form = actions.form
    val nav = navigation()
    val send by rememberUpdatedState(actions.onEvent)
    LaunchedEffect(entry) {
        // A calculation without a result keeps the number that was there
        snapshotFlow { entry.value.takeIf { entry.isTouched && !entry.isCalculating } }
            .filterNotNull()
            .collect { send(EditTransactionViewEvent.OnAmountChanged(it)) }
    }
    val isCurrent = isScreenCurrent()
    val isLoaded = state != null
    LaunchedEffect(isCurrent, isLoaded) {
        if (isCurrent && isLoaded && form.isAway) {
            form.isAway = false
            send(EditTransactionViewEvent.Refresh(nav.takeResult() as? Picked, form.side))
        }
    }
    val numbers = actions.numbers
    LaunchedEffect(numbers.value) {
        if (form.missing.field == MissingAmount && numbers.value != 0.0) form.missing.clear()
    }
    LaunchedEffect(numbers.quote?.value) {
        if (form.missing.field == MissingRate && numbers.quote?.value != null) form.missing.clear()
    }
}

/** The account that was picked, for the side that asked. */
internal fun NewEntryActions.pickAccount(state: EditTransactionViewState, side: AccountSide, id: UUID) {
    val account = state.accounts.find { it.id == id } ?: return
    lowerForChoice()
    onEvent(
        if (side == AccountSide.Destination) {
            EditTransactionViewEvent.OnToAccountChanged(account)
        } else {
            EditTransactionViewEvent.OnAccountChanged(account)
        }
    )
}

/** The form of a new transaction without its viewModel: for the pictures of a wide window. */
@Composable
fun NewEntryUi(
    screen: EditTransactionScreen,
    state: EditTransactionViewState,
    entry: KitEntry,
    modifier: Modifier = Modifier,
) {
    Box(modifier) {
        NewEntry(screen = screen, state = state, type = state.transactionType, entry = entry, onEvent = {})
    }
}
