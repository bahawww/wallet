package com.ivy.accounts

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.ivy.legacy.ui.kit.kitCurrencies
import com.ivy.legacy.ui.kit.rememberKitEntry
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.benda.AccountCard
import com.ivy.ui.kit.benda.AccountFace
import com.ivy.ui.kit.benda.CardKind
import com.ivy.ui.kit.frame.HoldConfirm
import com.ivy.ui.kit.frame.WaitSheet
import com.ivy.ui.kit.input.AmountSheet
import com.ivy.ui.kit.input.CurrencySheet
import com.ivy.ui.kit.input.IconSheet
import com.ivy.ui.kit.input.ListSheet
import com.ivy.ui.kit.kitIconOf
import com.ivy.ui.kit.model.OptionUi
import com.ivy.ui.kit.model.TileUi

/** The popup of a delete names at most so many kinds of what goes with the account. */
private const val MostKinds = 2

@Composable
internal fun EditPopups(
    popup: EditPopup,
    state: EditAccountState,
    form: AccountForm,
    face: AccountFace,
    onForm: (AccountForm) -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
) {
    val stored = state.stored
    val change = { new: AccountForm ->
        onForm(new)
        onClose()
    }
    when (popup) {
        EditPopup.None -> Unit
        EditPopup.Type -> ListSheet(
            title = stringResource(R.string.k3_common_type),
            options = AccountType.entries.map {
                OptionUi(
                    title = stringResource(it.label),
                    tile = TileUi.Plain(kitIconOf(it.icon)?.res ?: R.drawable.kit_cat_dompet),
                )
            },
            selected = form.type(stored).ordinal,
            onPick = { change(form.copy(pickedType = AccountType.entries[it])) },
            onDismiss = onClose,
        )

        EditPopup.Icon -> IconSheet(
            selected = kitIconOf(form.icon(stored))?.id,
            onPick = { change(form.copy(pickedIcon = it.id)) },
            onDismiss = onClose,
        )

        EditPopup.Currency -> CurrencySheet(
            currencies = kitCurrencies(form.currency),
            selected = form.currency,
            onPick = { change(form.inCurrency(it, stored, state.baseCurrency, state.rates)) },
            onDismiss = onClose,
            allowsFree = true,
        )

        EditPopup.Balance -> AmountSheet(
            title = stringResource(
                // Without a balance yet, this is where it starts
                if (stored?.balance == null) {
                    R.string.k3_account_opening
                } else {
                    R.string.k3_common_balance
                }
            ),
            entry = rememberKitEntry(
                value = form.balance ?: 0.0,
                currency = form.currency,
                allowsMinus = true,
            ),
            onSave = { change(form.copy(balance = it, isBalanceTyped = true)) },
            onDismiss = onClose,
            allowsZero = true,
            allowsMinus = true,
        )

        EditPopup.Delete -> if (stored != null) {
            DeletePopup(
                name = stored.name,
                losses = state.losses,
                face = face,
                onDelete = {
                    onClose()
                    onDelete()
                },
                onDismiss = onClose,
            )
        }
    }
    if (state.isWaiting) {
        WaitSheet(title = stringResource(R.string.k3_loan_wait))
    }
}

@Composable
private fun DeletePopup(
    name: String,
    losses: Losses,
    face: AccountFace,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val metrics = cardMetrics()
    val dark = Kit.colors.isDark
    val font = Kit.type.font
    val onlyName = AccountFace(
        key = face.key,
        name = face.name,
        amount = null,
        color = face.color,
        brand = face.brand,
        logo = face.logo,
        logoHeight = face.logoHeight,
        logoAspect = face.logoAspect,
        icon = face.icon,
    )
    HoldConfirm(
        title = stringResource(R.string.k3_accountedit_delete_title, name),
        text = lossText(losses),
        spoken = stringResource(R.string.k3_accountedit_delete_a11y, name),
        onConfirm = onDelete,
        onDismiss = onDismiss,
        item = { AccountCard(onlyName, metrics, CardKind.Popup, dark, font) },
    )
}

/** "352 transaksi dan 11 langganan ikut hilang, ...": the first two kinds that have something. */
@Composable
private fun lossText(losses: Losses): String {
    val kinds = listOf(
        R.plurals.k3_common_count_transactions to losses.transactions,
        R.plurals.k3_common_count_subscriptions to losses.subscriptions,
        R.plurals.k3_common_count_goals to losses.goals,
        R.plurals.k3_accountedit_n_templates to losses.templates,
    )
        .filter { it.second > 0 }
        .take(MostKinds)
        .map { (words, count) -> pluralStringResource(words, count, count) }
    return when (kinds.size) {
        0 -> stringResource(R.string.k3_accountedit_delete_only)
        1 -> stringResource(R.string.k3_accountedit_delete_one, kinds[0])
        else -> stringResource(R.string.k3_accountedit_delete_two, kinds[0], kinds[1])
    }
}
