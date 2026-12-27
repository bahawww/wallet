package com.ivy.ui.kit.input

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.ivy.ui.R
import com.ivy.ui.kit.frame.KitLayer
import com.ivy.ui.kit.frame.KitLayerKind
import com.ivy.ui.kit.model.CurrencyUi

/** [currencies] = `kitCurrencies(selected)` of legacy.ui.kit, in the order of the screen. [allowsFree] = "Pakai kode XYZ". [query] for a snapshot. */
@Composable
fun CurrencySheet(
    currencies: List<CurrencyUi>,
    selected: String?,
    onPick: (code: String) -> Unit,
    onDismiss: () -> Unit,
    title: String = stringResource(R.string.k3_common_currency),
    exclude: Set<String> = emptySet(),
    allowsFree: Boolean = false,
    query: String = "",
) {
    KitLayer(KitLayerKind.Sheet, onDismiss) { TODO("04 CurrencySheet") }
}
