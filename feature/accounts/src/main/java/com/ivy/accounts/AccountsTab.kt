package com.ivy.accounts

import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import com.ivy.design.system.animateAmountAsState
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
import com.ivy.ui.motion.ContainerKeys
import com.ivy.ui.motion.containerTransform
import com.ivy.ui.rememberScrollPositionListState
import com.ivy.wallet.ui.theme.components.ReorderModalSingleType
import java.util.UUID
import kotlin.math.absoluteValue
import kotlinx.collections.immutable.ImmutableList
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

/** Loads the accounts before their tab opens, so the rows do not arrive while it slides in. */
@Composable
fun PreloadAccounts() {
    val viewModel: AccountsViewModel = screenScopedViewModel()
    LaunchedEffect(viewModel) { viewModel.preload() }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BoxWithConstraintsScope.UI(
    state: AccountsState,
    onEvent: (AccountsEvent) -> Unit = {}
) {
    val nav = navigation()
    val ivyContext = com.ivy.legacy.ivyWalletCtx()
    val listState = rememberScrollPositionListState(key = "accounts_lazy_column")
    val shares = remember(state.accountsData, state.baseCurrency) {
        sharesOfTotal(state.accountsData, state.baseCurrency)
    }
    // Lives above the list, so the bar grows in with the first data and not again on scroll
    val sharesBar = remember { SharesBarState(if (state.isLoading) emptyList() else shares) }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            // The rows scroll under the floating bar and the gesture bar
            .windowInsetsPadding(
                WindowInsets.systemBars.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)
            )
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
        item(key = "title") {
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
            item(key = "total") {
                TotalBalance(
                    modifier = animateRow(),
                    state = state,
                    shares = shares,
                    sharesBar = sharesBar
                )
            }
        }

        if (state.accountsData.isEmpty() && !state.isLoading) {
            item(key = "empty") {
                EmptyState(
                    modifier = animateRow(),
                    icon = R.drawable.ic_accounts,
                    title = stringResource(R.string.no_accounts),
                    text = stringResource(R.string.no_accounts_description)
                )
            }
        }

        itemsIndexed(
            items = state.accountsData,
            key = { _, accountData -> accountData.account.id.value },
            contentType = { _, _ -> "account" }
        ) { index, accountData ->
            AccountRow(
                modifier = animateRow()
                    .containerTransform(
                        key = ContainerKeys.account(accountData.account.id.value),
                        shape = ListItemDefaults.segmentedShapes(
                            index = index,
                            count = state.accountsData.size
                        ).shape
                    ),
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

/** Rows fade in and out and glide to their new place. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LazyItemScope.animateRow(): Modifier = Modifier.animateItem(
    fadeInSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
    placementSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
    fadeOutSpec = MaterialTheme.motionScheme.fastEffectsSpec()
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TotalBalance(
    state: AccountsState,
    shares: ImmutableList<Share>,
    sharesBar: SharesBarState,
    modifier: Modifier = Modifier,
) {
    val total = state.totalBalanceWithoutExcluded.toDoubleOrNull() ?: 0.0
    val withExcluded = state.totalBalanceWithExcluded.toDoubleOrNull() ?: 0.0
    Column(modifier = modifier.padding(start = 8.dp, end = 8.dp, bottom = 24.dp)) {
        Text(
            text = stringResource(R.string.total_balance),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        TotalAmount(total, state.baseCurrency)
        if (state.accountsData.any { !it.account.includeInBalance }) {
            TotalWithExcluded(withExcluded, state.baseCurrency)
        }
        if (shares.size > 1) SharesOfTotal(shares, sharesBar)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TotalAmount(amount: Double, currency: String) {
    val shown by animateAmountAsState(amount, unit = currency)
    FitAmountText(
        text = amountText(shown, currency),
        style = MaterialTheme.typography.displaySmallEmphasized
    )
}

@Composable
private fun TotalWithExcluded(amount: Double, currency: String) {
    val shown by animateAmountAsState(amount, unit = currency)
    Text(
        text = "${stringResource(R.string.total_balance_excluded)}: " +
            amountText(shown, currency),
        style = MaterialTheme.typography.bodyMedium.tabularNumbers(),
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AccountRow(
    index: Int,
    count: Int,
    accountData: AccountData,
    baseCurrency: String,
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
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
        modifier = modifier,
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
            val hasBoth = accountData.monthlyIncome != 0.0 && accountData.monthlyExpenses != 0.0
            // Two amounts do not fit beside the label
            append(if (hasBoth) "\n" else "  ")
            if (accountData.monthlyIncome != 0.0) {
                withStyle(SpanStyle(color = incomeColor)) {
                    append("+${shortAmount(accountData.monthlyIncome, currency)}")
                }
            }
            if (accountData.monthlyExpenses != 0.0) {
                if (hasBoth) append("  ")
                append("\u2212${shortAmount(accountData.monthlyExpenses.absoluteValue, currency)}")
            }
        },
        style = MaterialTheme.typography.bodySmall.tabularNumbers()
    )
}

private fun shortAmount(amount: Double, currency: String): String =
    if (shouldShortAmount(amount)) shortenAmount(amount, currency) else amount.format(currency)

private fun amountText(amount: Double, currency: String): String =
    "${amount.format(currency)} $currency"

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
