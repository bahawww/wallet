package com.ivy.accounts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.base.legacy.Theme
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.IconAsset
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.design.l0_system.toComposeColor
import com.ivy.design.system.FitAmountText
import com.ivy.design.system.income
import com.ivy.design.system.tabularNumbers
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.data.model.AccountData
import com.ivy.legacy.ui.component.AccountIcon
import com.ivy.legacy.utils.format
import com.ivy.legacy.utils.horizontalSwipeListener
import com.ivy.legacy.utils.rememberSwipeListenerState
import com.ivy.legacy.utils.shortenAmount
import com.ivy.legacy.utils.shouldShortAmount
import com.ivy.navigation.TransactionsScreen
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.component.EmptyState
import com.ivy.ui.component.GroupedListArrangement
import com.ivy.ui.component.GroupedListItem
import com.ivy.ui.rememberScrollPositionListState
import com.ivy.wallet.ui.theme.components.ReorderModalSingleType
import java.util.UUID
import kotlin.math.absoluteValue
import kotlinx.collections.immutable.persistentListOf

@Composable
fun BoxWithConstraintsScope.AccountsTab() {
    val viewModel: AccountsViewModel = screenScopedViewModel()
    val uiState = viewModel.uiState()

    UI(
        state = uiState,
        onEvent = viewModel::onEvent
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BoxWithConstraintsScope.UI(
    state: AccountsState,
    onEvent: (AccountsEvent) -> Unit = {}
) {
    val nav = navigation()
    val ivyContext = com.ivy.legacy.ivyWalletCtx()
    var listState = rememberLazyListState()
    if (!state.accountsData.isEmpty()) {
        listState = rememberScrollPositionListState(
            key = "accounts_lazy_column",
            initialFirstVisibleItemIndex = ivyContext.accountsListState?.firstVisibleItemIndex ?: 0,
            initialFirstVisibleItemScrollOffset = ivyContext.accountsListState?.firstVisibleItemScrollOffset
                ?: 0
        )
    }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .horizontalSwipeListener(
                sensitivity = 200,
                state = rememberSwipeListenerState(),
                onSwipeLeft = {
                    ivyContext.selectMainTab(com.ivy.legacy.data.model.MainTab.MORE)
                },
                onSwipeRight = {
                    ivyContext.selectMainTab(com.ivy.legacy.data.model.MainTab.HOME)
                }
            ),
        state = listState,
        // The main screen draws its navigation bar and FAB over the bottom of this list.
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 180.dp),
        verticalArrangement = GroupedListArrangement
    ) {
        item {
            Row(
                modifier = Modifier.heightIn(min = 64.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 8.dp),
                    text = stringResource(R.string.accounts),
                    style = MaterialTheme.typography.headlineSmallEmphasized
                )
                IconButton(
                    modifier = Modifier.testTag("reorder_button"),
                    shapes = IconButtonDefaults.shapes(),
                    onClick = {
                        onEvent(AccountsEvent.OnReorderModalVisible(reorderVisible = true))
                    }
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_reorder),
                        contentDescription = stringResource(R.string.reorder)
                    )
                }
            }
        }

        if (!state.hideTotalBalance && state.accountsData.isNotEmpty()) {
            item { TotalBalance(state) }
        }

        if (state.accountsData.isEmpty() && !state.isLoading) {
            item {
                EmptyState(
                    icon = R.drawable.ic_accounts,
                    title = stringResource(R.string.no_accounts),
                    text = stringResource(R.string.no_accounts_description)
                )
            }
        }

        itemsIndexed(state.accountsData) { index, accountData ->
            AccountRow(
                index = index,
                count = state.accountsData.size,
                accountData = accountData,
                baseCurrency = state.baseCurrency,
                compact = state.compactAccountsModeEnabled,
                onClick = {
                    nav.navigateTo(
                        TransactionsScreen(
                            accountId = accountData.account.id.value,
                            categoryId = null
                        )
                    )
                }
            )
        }
    }

    ReorderModalSingleType(
        visible = state.reorderVisible,
        initialItems = state.accountsData,
        dismiss = {
            onEvent(AccountsEvent.OnReorderModalVisible(reorderVisible = false))
        },
        onReordered = {
            onEvent(AccountsEvent.OnReorder(reorderedList = it))
        }
    ) { _, item ->
        Text(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            text = item.account.name.value,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TotalBalance(state: AccountsState) {
    val total = state.totalBalanceWithoutExcluded.toDoubleOrNull() ?: 0.0
    val withExcluded = state.totalBalanceWithExcluded.toDoubleOrNull() ?: 0.0
    Column(modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 24.dp)) {
        Text(
            text = stringResource(R.string.total_balance),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FitAmountText(
            text = amountText(total, state.baseCurrency),
            style = MaterialTheme.typography.displaySmallEmphasized
        )
        if (state.accountsData.any { !it.account.includeInBalance }) {
            Text(
                text = "${stringResource(R.string.total_balance_excluded)}: " +
                    amountText(withExcluded, state.baseCurrency),
                style = MaterialTheme.typography.bodyMedium.tabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        SharesOfTotal(state.accountsData, state.baseCurrency)
    }
}

/** How the money is spread over the accounts. The colors are the ones of the account icons. */
@Composable
private fun SharesOfTotal(accounts: List<AccountData>, baseCurrency: String) {
    val shares = accounts
        .filter { it.account.includeInBalance }
        .mapNotNull { data ->
            // Without an exchange rate the balance can't be compared with the others
            val balance = data.balanceBaseCurrency
                ?: data.balance.takeIf { data.account.asset.code == baseCurrency }
            balance?.let { data.account.color.value.toComposeColor() to it }
        }
        .filter { (_, balance) -> balance > 0 }
        .sortedByDescending { (_, balance) -> balance }
    if (shares.size < 2) return

    val total = shares.sumOf { (_, balance) -> balance }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp)
            .height(12.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        shares.forEach { (color, balance) ->
            Box(
                modifier = Modifier
                    .weight((balance / total).toFloat().coerceAtLeast(MinShare))
                    .fillMaxHeight()
                    .background(color = color, shape = CircleShape)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AccountRow(
    index: Int,
    count: Int,
    accountData: AccountData,
    baseCurrency: String,
    compact: Boolean,
    onClick: () -> Unit
) {
    val account = accountData.account
    val currency = account.asset.code
    val showMonth = !compact &&
        (accountData.monthlyIncome != 0.0 || accountData.monthlyExpenses != 0.0)
    val excluded = !account.includeInBalance
    val balanceText = amountText(accountData.balance, currency)
    val baseText = accountData.balanceBaseCurrency?.takeIf { currency != baseCurrency }
        ?.let { amountText(it, baseCurrency) }
    val longAmount = maxOf(balanceText.length, baseText?.length ?: 0) *
        LocalDensity.current.fontScale > MaxTrailingChars
    val balance: @Composable () -> Unit = {
        Column(horizontalAlignment = if (longAmount) Alignment.Start else Alignment.End) {
            FitAmountText(
                text = balanceText,
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (baseText != null) {
                Text(
                    modifier = Modifier.testTag("baseCurrencyEquivalent"),
                    text = baseText,
                    style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    GroupedListItem(
        index = index,
        count = count,
        onClick = onClick,
        leading = {
            AccountIcon(
                iconName = account.icon?.id,
                color = account.color.value.toComposeColor(),
                size = if (compact) 40.dp else 48.dp
            )
        },
        supporting = if (showMonth || excluded || longAmount) {
            {
                Column {
                    if (longAmount) balance()
                    if (excluded) {
                        Text(stringResource(R.string.excluded))
                    }
                    if (showMonth) {
                        MonthCashflow(accountData, currency)
                    }
                }
            }
        } else {
            null
        },
        trailing = balance.takeUnless { longAmount }
    ) {
        Text(
            text = account.name.value,
            style = MaterialTheme.typography.bodyLargeEmphasized,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MonthCashflow(accountData: AccountData, currency: String) {
    val incomeColor = MaterialTheme.colorScheme.income
    Text(
        text = buildAnnotatedString {
            append(stringResource(R.string.this_month))
            if (accountData.monthlyIncome != 0.0) {
                append("  ")
                withStyle(SpanStyle(color = incomeColor)) {
                    append("+${shortAmount(accountData.monthlyIncome, currency)}")
                }
            }
            if (accountData.monthlyExpenses != 0.0) {
                append("  \u2212${shortAmount(accountData.monthlyExpenses.absoluteValue, currency)}")
            }
        },
        style = MaterialTheme.typography.bodySmall.tabularNumbers()
    )
}

private fun shortAmount(amount: Double, currency: String): String =
    if (shouldShortAmount(amount)) shortenAmount(amount) else amount.format(currency)

private fun amountText(amount: Double, currency: String): String =
    "${amount.format(currency)} $currency"

private const val MinShare = 0.02f

/** A longer balance goes below the name, or it leaves no space for the name. */
private const val MaxTrailingChars = 16

@Preview
@Composable
private fun PreviewAccountsTabCompactModeDisabled(theme: Theme = Theme.LIGHT) {
    IvyWalletPreview(theme = theme) {
        AccountsTabPreviewContent(compactAccountsModeEnabled = false)
    }
}

@Preview
@Composable
private fun PreviewAccountsTabCompactModeEnabled(theme: Theme = Theme.LIGHT) {
    IvyWalletPreview(theme = theme) {
        AccountsTabPreviewContent(compactAccountsModeEnabled = true)
    }
}

@Composable
private fun BoxWithConstraintsScope.AccountsTabPreviewContent(compactAccountsModeEnabled: Boolean) {
    val acc1 = Account(
        id = AccountId(UUID.randomUUID()),
        name = NotBlankTrimmedString.unsafe("Phyre"),
        color = ColorInt(MaterialTheme.colorScheme.primary.toArgb()),
        asset = AssetCode.unsafe("USD"),
        icon = null,
        includeInBalance = true,
        orderNum = 0.0,
    )

    val acc2 = Account(
        id = AccountId(UUID.randomUUID()),
        name = NotBlankTrimmedString.unsafe("DSK"),
        color = ColorInt(MaterialTheme.colorScheme.tertiary.toArgb()),
        asset = AssetCode.unsafe("USD"),
        icon = null,
        includeInBalance = true,
        orderNum = 0.0,
    )

    val acc3 = Account(
        id = AccountId(UUID.randomUUID()),
        name = NotBlankTrimmedString.unsafe("Revolut"),
        color = ColorInt(MaterialTheme.colorScheme.primary.toArgb()),
        asset = AssetCode.unsafe("USD"),
        icon = IconAsset.unsafe("revolut"),
        includeInBalance = true,
        orderNum = 0.0,
    )

    val acc4 = Account(
        id = AccountId(UUID.randomUUID()),
        name = NotBlankTrimmedString.unsafe("Cash"),
        color = ColorInt(MaterialTheme.colorScheme.primary.toArgb()),
        asset = AssetCode.unsafe("USD"),
        icon = IconAsset.unsafe("cash"),
        includeInBalance = true,
        orderNum = 0.0,
    )
    val state = AccountsState(
        baseCurrency = "BGN",
        accountsData = persistentListOf(
            AccountData(
                account = acc1,
                balance = 2125.0,
                balanceBaseCurrency = null,
                monthlyExpenses = 920.0,
                monthlyIncome = 3045.0
            ),
            AccountData(
                account = acc2,
                balance = 12125.21,
                balanceBaseCurrency = null,
                monthlyExpenses = 1350.50,
                monthlyIncome = 8000.48
            ),
            AccountData(
                account = acc3,
                balance = 1200.0,
                balanceBaseCurrency = 1979.64,
                monthlyExpenses = 750.0,
                monthlyIncome = 1000.30
            ),
            AccountData(
                account = acc4,
                balance = 820.0,
                balanceBaseCurrency = null,
                monthlyExpenses = 340.0,
                monthlyIncome = 400.0
            ),
        ),
        totalBalanceWithExcluded = "25.54",
        totalBalanceWithExcludedText = "BGN 25.54",
        totalBalanceWithoutExcluded = "25.54",
        totalBalanceWithoutExcludedText = "BGN 25.54",
        reorderVisible = false,
        compactAccountsModeEnabled = compactAccountsModeEnabled,
        hideTotalBalance = false
    )
    UI(state = state)
}

/** For screen shot testing **/
@Composable
fun AccountsTabNonCompactUITest(dark: Boolean) {
    val theme = when (dark) {
        true -> Theme.DARK
        false -> Theme.LIGHT
    }
    PreviewAccountsTabCompactModeDisabled(theme)
}

/** For screen shot testing **/
@Composable
fun AccountsTabCompactUITest(dark: Boolean) {
    val theme = when (dark) {
        true -> Theme.DARK
        false -> Theme.LIGHT
    }
    PreviewAccountsTabCompactModeEnabled(theme)
}
