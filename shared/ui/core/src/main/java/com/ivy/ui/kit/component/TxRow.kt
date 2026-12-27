package com.ivy.ui.kit.component

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.ui.kit.frame.HoldAction
import com.ivy.ui.kit.model.DayUi
import com.ivy.ui.kit.model.TxPlace
import com.ivy.ui.kit.model.TxUi

/** One transaction, the table in 03. Flies with `tx-<id>`. [note] takes the place of the line below the name: "Udah ada".
 * [words] = what is searched, any case: a text of the row with one of them shows the matches in on and the rest in on2, the others stay as they are. */
@Composable
fun TxRow(
    tx: TxUi,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    place: TxPlace = TxPlace.Anywhere,
    note: String? = null,
    selected: Boolean = false,
    actions: List<HoldAction> = emptyList(),
    words: List<String> = emptyList(),
) {
    TODO("03 TxRow")
}

/** [value] at the right in on2. [onClick] makes the whole title a button (folded "Berikutnya"). [end] = arrow, pill or a link. */
@Composable
fun DayHeader(
    title: String,
    modifier: Modifier = Modifier,
    value: String? = null,
    top: Dp = 30.dp,
    bottom: Dp = 6.dp,
    minHeight: Dp = 32.dp,
    end: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    TODO("03 DayHeader")
}

/** DayHeader and rows of each day. [firstTop] = above the first title. [actions] = [com.ivy.ui.kit.frame.txActions] of the page. [words], [note]: see TxRow. */
fun LazyListScope.txDays(
    days: List<DayUi>,
    onClick: (TxUi) -> Unit,
    actions: @Composable (TxUi) -> List<HoldAction>,
    place: TxPlace = TxPlace.Anywhere,
    firstTop: Dp = 30.dp,
    words: List<String> = emptyList(),
    note: (TxUi) -> String? = { null },
) {
    TODO("03 TxRow")
}
