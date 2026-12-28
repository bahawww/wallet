package com.ivy.exchangerates

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ivy.wallet.domain.data.IvyCurrency
import com.ivy.legacy.ui.kit.kitCurrencies
import com.ivy.legacy.ui.kit.rememberKitEntry
import com.ivy.ui.R
import com.ivy.ui.kit.component.KitPill
import com.ivy.ui.kit.component.KitPillSize
import com.ivy.ui.kit.component.KitTile
import com.ivy.ui.kit.frame.BarIcon
import com.ivy.ui.kit.frame.ConfirmPopup
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.LocalKitOverlay
import com.ivy.ui.kit.input.AmountSheet
import com.ivy.ui.kit.input.CurrencySheet
import com.ivy.ui.kit.kitSymbol
import com.ivy.ui.kit.model.TileUi
import java.io.Serializable

internal sealed interface RatesPopup : Serializable {
    data object None : RatesPopup {
        private fun readResolve(): Any = None
    }

    /** "Tambah mata uang". */
    data object Add : RatesPopup {
        private fun readResolve(): Any = Add
    }

    /** The sheet of one rate; [isNew] = not listed until it is saved. */
    data class Rate(val code: String, val isNew: Boolean) : RatesPopup

    data class Delete(val code: String) : RatesPopup
}

@Composable
internal fun RatesPopups(
    state: RatesState,
    popup: RatesPopup,
    onOpen: (RatesPopup) -> Unit,
    onEvent: (RatesEvent) -> Unit,
) {
    val close = { onOpen(RatesPopup.None) }
    when (popup) {
        RatesPopup.None -> Unit
        RatesPopup.Add -> CurrencySheet(
            currencies = kitCurrencies(null),
            selected = null,
            onPick = { code ->
                val isListed = state.rows.any { it.code == code }
                if (isListed || code in state.known) {
                    onEvent(RatesEvent.Add(code))
                    close()
                } else {
                    onOpen(RatesPopup.Rate(code, isNew = true))
                }
            },
            onDismiss = close,
            title = stringResource(R.string.k3_frame_add_currency),
            exclude = setOf(state.base),
            allowsFree = true,
        )

        is RatesPopup.Rate -> RateSheet(state, popup, onOpen, onEvent)
        is RatesPopup.Delete -> DeletePopup(state, popup.code, close, onEvent)
    }
}

@Composable
private fun RateSheet(
    state: RatesState,
    popup: RatesPopup.Rate,
    onOpen: (RatesPopup) -> Unit,
    onEvent: (RatesEvent) -> Unit,
) {
    val row = state.rows.firstOrNull { it.code == popup.code }
    val old = row?.price?.let(::editedPrice) ?: 0.0
    val entry = rememberKitEntry(popup.code, value = old, currency = state.base, decimals = 12, replaces = true)
    val name = rateName(popup.code)
    val delete = stringResource(R.string.k3_rates_a11y_delete, name)
    val close = { onOpen(RatesPopup.None) }
    AmountSheet(
        title = stringResource(R.string.k3_rates_one, name),
        entry = entry,
        onSave = { price ->
            // An untouched automatic rate stays automatic
            if (price != old) onEvent(RatesEvent.SetRate(popup.code, price))
            if (popup.isNew) onEvent(RatesEvent.Add(popup.code))
            close()
        },
        onDismiss = close,
        action = {
            if (row?.canDelete == true) {
                BarIcon(R.drawable.kit_b_trash, delete, { onOpen(RatesPopup.Delete(popup.code)) }, size = TrashIcon)
            }
        },
        below = {
            if (row?.isOwn == true && IvyCurrency.fromCode(popup.code) != null) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = AutoTop, bottom = AutoBottom),
                    contentAlignment = Alignment.Center,
                ) {
                    KitPill(
                        text = stringResource(R.string.k3_rates_use_auto),
                        onClick = {
                            onEvent(RatesEvent.UseAutomatic(popup.code))
                            close()
                        },
                        size = KitPillSize.Small,
                    )
                }
            }
        },
    )
}

@Composable
private fun DeletePopup(state: RatesState, code: String, onDismiss: () -> Unit, onEvent: (RatesEvent) -> Unit) {
    val name = rateName(code)
    val overlay = LocalKitOverlay.current
    val deleted = stringResource(R.string.k3_common_item_deleted, name)
    val isOwn = state.rows.any { it.code == code && it.isOwn }
    val lost = stringResource(R.string.k3_rates_delete_text)
    ConfirmPopup(
        title = stringResource(R.string.k3_common_delete_title, name),
        confirm = stringResource(R.string.k3_common_delete),
        onConfirm = {
            onEvent(RatesEvent.Delete(code))
            onDismiss()
            overlay.show(KitToast(deleted))
        },
        onDismiss = onDismiss,
        text = lost.takeIf { isOwn },
        item = { KitTile(TileUi.Letter(kitSymbol(code), isPlain = true), size = PopupTile) },
    )
}

private val TrashIcon = 22.dp
private val AutoTop = 10.dp
private val AutoBottom = 14.dp
private val PopupTile = 60.dp
