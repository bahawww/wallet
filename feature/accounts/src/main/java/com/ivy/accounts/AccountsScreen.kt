package com.ivy.accounts

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ivy.legacy.ui.kit.rememberKitEntry
import com.ivy.navigation.BalanceForecastScreen
import com.ivy.navigation.EditAccountScreen
import com.ivy.navigation.Screen
import com.ivy.navigation.TransactionsScreen
import com.ivy.navigation.isPaneSelected
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.kit.component.BigNumber
import com.ivy.ui.kit.component.KitOpens
import com.ivy.ui.kit.component.KitRow
import com.ivy.ui.kit.component.PlainTile
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.frame.Skeleton
import com.ivy.ui.kit.frame.SkeletonBox
import com.ivy.ui.kit.frame.heroKey
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.input.AmountSheet
import com.ivy.ui.kit.kitIconOf
import com.ivy.ui.kit.model.AccountUi
import java.util.UUID

private val RowsGap = 20.dp
private val FillGap = 24.dp
private val SkeletonWidth = 64.dp
private val SkeletonHeight = 11.dp

/** What is open above the page. */
/** The block of the number is as wide as this while it loads. */
private const val LoadingWidth = "12.450.000"

internal enum class AccountsPopup { None, Total, Reserve, Sort, Fill }

@Composable
fun AccountsScreenImpl() {
    val viewModel: AccountsViewModel = screenScopedViewModel()
    val nav = navigation()
    AccountsPage(
        state = viewModel.uiState(),
        onEvent = viewModel::onEvent,
        onBack = { nav.back() },
        onOpen = { nav.navigateTo(it) },
    )
}

@Composable
internal fun AccountsPage(
    state: AccountsState,
    onEvent: (AccountsEvent) -> Unit,
    onBack: () -> Unit,
    onOpen: (Screen) -> Unit,
    opened: AccountsPopup = AccountsPopup.None,
) {
    var popup by rememberSaveable { mutableStateOf(opened) }
    val openAccount = { id: UUID -> onOpen(TransactionsScreen(accountId = id)) }
    val label = stringResource(
        if (state.spent != null) R.string.k3_common_expense else R.string.k3_common_total_balance
    )
    val number = if (state.isLoading) null else state.spent ?: state.total
    val mini = number?.let { money(it, state.baseCurrency) }
    val title = stringResource(R.string.k3_common_account)

    KitPage(bar = { KitBar(title = title, onBack = onBack, mini = mini) }) {
        item(key = "total") {
            // A new app has no line of the parts: there is nothing to show yet
            val hasParts = !state.isLoading && !state.isNewApp && state.accounts.isNotEmpty()
            BigNumber(
                value = number,
                label = label,
                currency = state.baseCurrency,
                opens = if (hasParts) KitOpens.Sheet else KitOpens.Nothing,
                onClick = if (hasParts) {
                    { popup = AccountsPopup.Total }
                } else {
                    null
                },
                loadingText = LoadingWidth,
                isLabelLoading = state.isLoading,
                flyKey = number?.let { heroKey(label, it, state.baseCurrency) },
            )
        }
        item(key = "cards") {
            when {
                state.accounts.isNotEmpty() -> AccountStacks(
                    state = state,
                    onAccount = openAccount,
                    // A new app has its own order, there is nothing to sort by hand yet
                    onHold = if (state.accounts.size > 1 && !state.isNewApp) {
                        { popup = AccountsPopup.Sort }
                    } else {
                        null
                    },
                )
                !state.isLoading -> AddAccountCard(
                    isCompact = state.isCompact,
                    onClick = { onOpen(EditAccountScreen(accountId = null)) },
                )
            }
        }
        item(key = "rows") {
            if (state.accounts.isNotEmpty()) {
                Rows(
                    state = state,
                    onForecast = { onOpen(BalanceForecastScreen()) },
                    onPopup = { popup = it },
                )
            }
        }
    }

    Popups(
        popup = popup,
        state = state,
        onEvent = onEvent,
        openAccount = openAccount,
        close = { popup = AccountsPopup.None },
    )
    FailureToast(
        failed = state.failed,
        onShown = { onEvent(AccountsEvent.FailureShown) },
        onRetry = onEvent,
    )
}

@Composable
private fun Popups(
    popup: AccountsPopup,
    state: AccountsState,
    onEvent: (AccountsEvent) -> Unit,
    openAccount: (UUID) -> Unit,
    close: () -> Unit,
) {
    when (popup) {
        AccountsPopup.None -> Unit
        AccountsPopup.Total -> TotalSheet(
            accounts = state.accounts,
            baseCurrency = state.baseCurrency,
            onAccount = {
                close()
                openAccount(it)
            },
            onDismiss = close,
        )
        AccountsPopup.Reserve -> ReserveSheet(
            state = state,
            onSave = {
                close()
                onEvent(AccountsEvent.SetReserve(it))
            },
            onDismiss = close,
        )
        AccountsPopup.Sort -> SortAccountsSheet(state = state, onEvent = onEvent, onDismiss = close)
        AccountsPopup.Fill -> state.toFill?.let { account ->
            FillSheet(
                account = account,
                onSave = {
                    close()
                    onEvent(AccountsEvent.FillBalance(account.id, it))
                },
                onDismiss = close,
            )
        }
    }
}

@Composable
private fun Rows(
    state: AccountsState,
    onForecast: () -> Unit,
    onPopup: (AccountsPopup) -> Unit,
) {
    Column {
        if (state.isNewApp) {
            state.toFill?.let { account ->
                Spacer(Modifier.height(FillGap))
                KitRow(
                    title = stringResource(R.string.k3_account_fill, account.name),
                    tile = { PlainTile(kitIconOf(account.icon)?.res ?: R.drawable.kit_cat_dompet) },
                    onClick = { onPopup(AccountsPopup.Fill) },
                )
            }
        } else {
            Spacer(Modifier.height(RowsGap))
            Overview(state = state, onForecast = onForecast, onPopup = onPopup)
        }
    }
}

@Composable
private fun Overview(
    state: AccountsState,
    onForecast: () -> Unit,
    onPopup: (AccountsPopup) -> Unit,
) {
    val left = state.total - state.reserve - state.dueOut
    OverviewRow(
        title = stringResource(R.string.k3_common_balance_month_end),
        value = money(state.monthEnd, state.baseCurrency),
        opens = KitOpens.Page,
        isLoading = state.isLoading,
        onClick = onForecast,
    )
    OverviewRow(
        title = stringResource(R.string.k3_account_reserve),
        value = money(state.reserve, state.baseCurrency),
        subvalue = if (left < 0) {
            stringResource(R.string.k3_account_reserve_short, money(-left, state.baseCurrency))
        } else {
            null
        },
        opens = KitOpens.Sheet,
        isLoading = state.isLoading,
        onClick = { onPopup(AccountsPopup.Reserve) },
    )
    if (state.accounts.size > 1) {
        OverviewRow(
            title = stringResource(R.string.k3_account_order),
            value = stringResource(
                if (state.isOwnOrder) R.string.k3_account_order_own else R.string.k3_common_balance
            ),
            opens = KitOpens.Sheet,
            isLoading = state.isLoading,
            onClick = { onPopup(AccountsPopup.Sort) },
        )
    }
}

@Composable
private fun OverviewRow(
    title: String,
    value: String,
    opens: KitOpens,
    isLoading: Boolean,
    onClick: () -> Unit,
    subvalue: String? = null,
) {
    if (isLoading) {
        KitRow(
            title = title,
            opens = opens,
            end = { Skeleton { SkeletonBox(SkeletonWidth, SkeletonHeight) } },
        )
    } else {
        KitRow(
            title = title,
            value = value,
            subvalue = subvalue,
            opens = opens,
            selected = opens == KitOpens.Page && isPaneSelected { it is BalanceForecastScreen },
            onClick = onClick,
        )
    }
}

@Composable
private fun FillSheet(
    account: AccountUi,
    onSave: (Double) -> Unit,
    onDismiss: () -> Unit,
) {
    AmountSheet(
        title = stringResource(R.string.k3_common_balance_of, account.name),
        entry = rememberKitEntry(
            account.id,
            value = 0.0,
            currency = account.currency,
            allowsMinus = true,
        ),
        onSave = onSave,
        onDismiss = onDismiss,
        allowsZero = true,
        allowsMinus = true,
    )
}
