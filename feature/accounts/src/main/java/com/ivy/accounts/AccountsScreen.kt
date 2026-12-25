package com.ivy.accounts

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.base.legacy.Theme
import com.ivy.base.model.TransactionType
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.IconAsset
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.design.system.rowTitle
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.data.model.AccountData
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.TransactionsScreen
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.component.ActionChip
import com.ivy.ui.component.BarIconButton
import com.ivy.ui.component.EmptyState
import com.ivy.ui.component.NumberHeader
import com.ivy.ui.component.TabBottomSpace
import com.ivy.ui.component.WalletScaffold
import com.ivy.ui.component.isScrolledPast
import com.ivy.ui.rememberScrollPositionListState
import com.ivy.wallet.ui.theme.components.ReorderModalSingleType
import com.ivy.wallet.ui.theme.modal.edit.AccountModal
import com.ivy.wallet.ui.theme.modal.edit.AccountModalData
import java.time.LocalDate
import java.util.UUID
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** The total balance, what is planned to leave it, and every account. */
@Composable
fun AccountsScreenImpl() {
    val viewModel: AccountsViewModel = screenScopedViewModel()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        UI(state = viewModel.uiState(), onEvent = viewModel::onEvent)
    }
}

@Composable
private fun BoxWithConstraintsScope.UI(
    state: AccountsState,
    onEvent: (AccountsEvent) -> Unit = {}
) {
    val nav = navigation()
    var newAccount by remember { mutableStateOf<AccountModalData?>(null) }
    var duePaymentsVisible by remember { mutableStateOf(false) }
    var reserveToEdit by remember { mutableStateOf<ReserveSheetData?>(null) }

    val listState = rememberScrollPositionListState(key = "accounts_lazy_column")
    WalletScaffold(
        title = stringResource(R.string.accounts),
        onBack = { nav.back() },
        isScrolled = listState.isScrolledPast(),
        actions = {
            if (state.accountsData.size > 1) {
                BarIconButton(
                    modifier = Modifier.testTag("reorder_button"),
                    icon = R.drawable.ic_reorder,
                    contentDescription = stringResource(R.string.reorder),
                    onClick = { onEvent(AccountsEvent.OnReorderModalVisible(reorderVisible = true)) }
                )
            }
            ActionChip(
                modifier = Modifier.padding(end = 4.dp),
                text = stringResource(R.string.add),
                icon = R.drawable.ic_add,
                onClick = {
                    newAccount = AccountModalData(
                        account = null,
                        baseCurrency = state.baseCurrency,
                        balance = 0.0
                    )
                }
            )
        }
    ) { innerPadding ->
        AccountsList(
            state = state,
            listState = listState,
            innerPadding = innerPadding,
            onDuePayments = { duePaymentsVisible = true },
            onReserve = {
                reserveToEdit = ReserveSheetData(
                    reserve = state.reserve,
                    totalBalance = state.totalBalance.takeUnless { state.hideTotalBalance },
                    options = reserveOptions(state.totalBalance, state.baseCurrency),
                    currency = state.baseCurrency
                )
            },
            onAccount = { nav.navigateTo(TransactionsScreen(accountId = it.account.id.value)) }
        )
    }

    DuePaymentsSheet(
        visible = duePaymentsVisible,
        payments = state.duePayments,
        baseCurrency = state.baseCurrency,
        dismiss = { duePaymentsVisible = false },
        onPayment = {
            duePaymentsVisible = false
            nav.navigateTo(EditTransactionScreen(initialTransactionId = it.id, type = it.type))
        }
    )
    ReserveSheet(
        data = reserveToEdit,
        dismiss = { reserveToEdit = null },
        onSave = { onEvent(AccountsEvent.SetReserve(it)) }
    )
    AccountModal(
        modal = newAccount,
        onCreateAccount = { onEvent(AccountsEvent.CreateAccount(it)) },
        onEditAccount = { _, _ -> },
        dismiss = { newAccount = null }
    )
    ReorderModalSingleType(
        visible = state.reorderVisible,
        initialItems = state.accountsData,
        dismiss = { onEvent(AccountsEvent.OnReorderModalVisible(reorderVisible = false)) },
        onReordered = { onEvent(AccountsEvent.OnReorder(reorderedList = it)) }
    ) { _, item ->
        Text(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            text = item.account.name.value,
            style = MaterialTheme.typography.rowTitle
        )
    }
}

@Composable
private fun AccountsList(
    state: AccountsState,
    listState: LazyListState,
    innerPadding: PaddingValues,
    onDuePayments: () -> Unit,
    onReserve: () -> Unit,
    onAccount: (AccountData) -> Unit,
) {
    val groups = remember(state.accountsData, state.baseCurrency) {
        accountGroups(state.accountsData, state.baseCurrency)
    }
    val showDuePayments = state.duePayments.isNotEmpty() && !state.hideTotalBalance
    val showReserve = state.hasTransactions || state.reserve > 0
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(
            start = 16.dp,
            top = innerPadding.calculateTopPadding(),
            end = 16.dp,
            bottom = innerPadding.calculateBottomPadding() + TabBottomSpace
        )
    ) {
        if (!state.hideTotalBalance) {
            item(key = "total") {
                NumberHeader(
                    modifier = Modifier.padding(top = 8.dp, bottom = 20.dp),
                    label = stringResource(R.string.total_balance),
                    number = if (state.isLoading) {
                        ""
                    } else {
                        amountText(state.totalBalance, state.baseCurrency)
                    },
                    currency = state.baseCurrency
                )
            }
        }
        if (state.isLoading) return@LazyColumn

        if (state.accountsData.isEmpty()) {
            item(key = "empty") {
                EmptyState(
                    icon = R.drawable.ic_accounts,
                    title = stringResource(R.string.no_accounts),
                    text = stringResource(R.string.no_accounts_description)
                )
            }
            return@LazyColumn
        }
        if (showDuePayments || showReserve) {
            item(key = "free") {
                FreeBalanceCard(
                    state = state,
                    onDuePayments = onDuePayments.takeIf { showDuePayments },
                    onReserve = onReserve.takeIf { showReserve }
                )
                Spacer(Modifier.height(16.dp))
            }
        }
        accounts(groups, state.baseCurrency, onAccount)
    }
}

private fun previewAccount(id: Long, name: String, icon: String, currency: String = "IDR") = Account(
    id = AccountId(UUID(0L, id)),
    name = NotBlankTrimmedString.unsafe(name),
    asset = AssetCode.unsafe(currency),
    color = ColorInt(0),
    icon = IconAsset.unsafe(icon),
    includeInBalance = true,
    orderNum = id.toDouble(),
)

private fun Account.with(balance: Double, inBaseCurrency: Double? = null) = AccountData(
    account = this,
    balance = balance,
    balanceBaseCurrency = inBaseCurrency,
    monthlyExpenses = 0.0,
    monthlyIncome = 0.0
)

private fun previewDuePayment(id: Long, title: String, day: Int, amount: Double) = DuePayment(
    id = UUID(1L, id),
    type = TransactionType.EXPENSE,
    title = title,
    category = null,
    dueDate = LocalDate.of(2099, 12, day),
    amount = amount,
    currency = "IDR"
)

internal val previewDuePayments: ImmutableList<DuePayment> = persistentListOf(
    previewDuePayment(1L, "Telkomsel", day = 28, amount = 115_000.0),
    previewDuePayment(2L, "IndiHome", day = 30, amount = 385_000.0),
)

private val previewState = AccountsState(
    isLoading = false,
    baseCurrency = "IDR",
    accountsData = persistentListOf(
        previewAccount(1L, "BCA", "bank").with(balance = 8_465_500.0),
        previewAccount(2L, "Dana darurat", "safe").with(balance = 2_000_000.0),
        previewAccount(3L, "GoPay", "account").with(balance = 1_284_500.0),
        previewAccount(4L, "Tunai", "cash").with(balance = 700_000.0),
    ),
    totalBalance = 12_450_000.0,
    duePayments = previewDuePayments,
    balanceAfterDuePayments = 11_950_000.0,
    reserve = 1_000_000.0,
    hasTransactions = true,
    reorderVisible = false,
    hideTotalBalance = false,
)

/** Before the first transaction. */
private val previewNew = previewState.copy(
    accountsData = previewState.accountsData.map { it.copy(balance = 0.0) }.toImmutableList(),
    totalBalance = 0.0,
    duePayments = persistentListOf(),
    balanceAfterDuePayments = 0.0,
    reserve = 0.0,
    hasTransactions = false
)

/** Many accounts with long names, long amounts, a debt, another currency and excluded ones. */
private val previewLong = previewState.copy(
    accountsData = persistentListOf(
        previewAccount(1L, "Tabungan untuk rumah baru di Yogyakarta", "house")
            .with(balance = 9_999_999_999_999.0),
        previewAccount(2L, "Revolut", "revolut", currency = "USD")
            .with(balance = 1_200.5, inBaseCurrency = 19_608_166.0),
        previewAccount(3L, "Kartu kredit", "bank").with(balance = -1_250_000.0),
        previewAccount(4L, "Dana darurat", "safe").with(balance = 2_000_000.0),
        previewAccount(5L, "Tunai", "cash").with(balance = 700_000.0),
        previewAccount(6L, "Tabungan anak", "family").copy(includeInBalance = false)
            .with(balance = 15_000_000.0),
        previewAccount(7L, "Deposito", "safe").copy(includeInBalance = false)
            .with(balance = 50_000_000.0),
    ),
    totalBalance = 10_000_021_058_165.0,
    balanceAfterDuePayments = -500_000.0,
    reserve = 0.0
)

@Preview
@Composable
private fun PreviewAccounts(
    theme: Theme = Theme.LIGHT,
    amoledDark: Boolean = false,
    state: AccountsState = previewState,
) {
    IvyWalletPreview(theme, amoledDark) { UI(state) }
}

/** For screenshot testing */
@Composable
fun AccountsUiTest(isDark: Boolean) = PreviewAccounts(themeOf(isDark))

/** For screenshot testing */
@Composable
fun NewAccountsUiTest(isDark: Boolean) = PreviewAccounts(themeOf(isDark), state = previewNew)

/** For screenshot testing */
@Composable
fun LongAccountsUiTest(isDark: Boolean) =
    PreviewAccounts(themeOf(isDark), amoledDark = isDark, state = previewLong)

private fun themeOf(isDark: Boolean) = if (isDark) Theme.DARK else Theme.LIGHT
