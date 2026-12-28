package com.ivy.accounts

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ivy.legacy.ui.kit.rememberKitEntry
import com.ivy.ui.R
import com.ivy.ui.kit.component.BigNumber
import com.ivy.ui.kit.component.BigPlace
import com.ivy.ui.kit.component.KitRow
import com.ivy.ui.kit.component.Segmented
import com.ivy.ui.kit.frame.KitSheet
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.input.AmountSheet
import com.ivy.ui.kit.component.KitButton
import com.ivy.ui.kit.kitShort
import kotlin.math.abs
import kotlinx.collections.immutable.toImmutableList

private val NumberTop = 14.dp
private val NumberBottom = 28.dp

/** "Saldo cadangan": what is left to spend with the amount that is chosen. Saved by Simpan. */
@Composable
internal fun ReserveSheet(
    state: AccountsState,
    onSave: (Double) -> Unit,
    onDismiss: () -> Unit,
) {
    var chosen by rememberSaveable { mutableStateOf(state.reserve) }
    var isTyping by rememberSaveable { mutableStateOf(false) }
    val options = remember(state.total, state.baseCurrency) {
        listOf(0.0) + reserveOptions(state.total, state.baseCurrency)
    }
    val left = state.total - chosen - state.dueOut
    val locale = kitLocale()
    val title = stringResource(R.string.k3_account_reserve)

    KitSheet(
        title = title,
        onDismiss = onDismiss,
        button = { KitButton(stringResource(R.string.k3_common_save), onClick = { onSave(chosen) }) },
    ) {
        BigNumber(
            value = abs(left),
            label = stringResource(
                if (left < 0) {
                    R.string.k3_account_reserve_below
                } else {
                    R.string.k3_account_reserve_available
                }
            ),
            currency = state.baseCurrency,
            place = BigPlace.Sheet,
            // The picture leaves this number the room it has on a page
            top = NumberTop,
            bottom = NumberBottom,
        )
        Segmented(
            items = options.map { kitShort(it, state.baseCurrency, locale) }.toImmutableList(),
            selected = options.indexOf(chosen),
            description = stringResource(R.string.k3_account_reserve_options),
            onSelect = { chosen = options[it] },
        )
        KitRow(
            title = stringResource(R.string.k3_account_reserve_other),
            value = if (chosen in options) {
                stringResource(R.string.k3_account_enter)
            } else {
                money(chosen, state.baseCurrency)
            },
            isValueQuiet = chosen in options,
            onClick = { isTyping = true },
        )
    }

    if (isTyping) {
        AmountSheet(
            title = title,
            entry = rememberKitEntry(value = chosen, currency = state.baseCurrency),
            onSave = {
                chosen = it
                isTyping = false
            },
            onDismiss = { isTyping = false },
            ok = stringResource(R.string.k3_common_use),
            allowsZero = true,
        )
    }
}
