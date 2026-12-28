package com.ivy.accounts

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.ivy.legacy.ui.kit.tile
import com.ivy.ui.R
import com.ivy.ui.kit.frame.SheetLink
import com.ivy.ui.kit.frame.SortGroup
import com.ivy.ui.kit.frame.SortSheet
import com.ivy.ui.kit.model.OptionUi

/** "Urutkan": the rows in the order of the screen, every move is saved at once. */
@Composable
internal fun SortAccountsSheet(
    state: AccountsState,
    onEvent: (AccountsEvent) -> Unit,
    onDismiss: () -> Unit,
) {
    val outsideTitle = stringResource(R.string.k3_account_outside)
    val groups = sortRows(state.accounts).mapIndexed { index, accounts ->
        SortGroup(
            title = outsideTitle.takeIf { index > 0 && accounts.isNotEmpty() },
            rows = accounts.map { OptionUi(title = it.name, tile = it.tile(), key = it.id) },
        )
    }
    SortSheet(
        title = stringResource(R.string.k3_common_sort),
        groups = groups,
        onMove = { group, from, to ->
            onEvent(AccountsEvent.Reorder(moved(state.accounts, group, from, to)))
        },
        onDismiss = onDismiss,
        action = {
            if (state.isOwnOrder) {
                SheetLink(
                    text = stringResource(R.string.k3_account_order_reset),
                    onClick = {
                        onEvent(AccountsEvent.OrderByBalance)
                        onDismiss()
                    },
                    isSmall = true,
                )
            }
        },
    )
}
