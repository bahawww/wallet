package com.ivy.loans.loan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ivy.base.legacy.Theme
import com.ivy.data.model.LoanType
import com.ivy.design.system.FitAmountText
import com.ivy.design.system.pairNumber
import com.ivy.design.system.rowAmount
import com.ivy.design.system.rowDetail
import com.ivy.design.system.rowTitle
import com.ivy.design.system.tabularNumbers
import com.ivy.design.system.userColor
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.datamodel.Loan
import com.ivy.legacy.ivyWalletCtx
import com.ivy.legacy.ui.component.transaction.Minus
import com.ivy.legacy.utils.format
import com.ivy.legacy.utils.getDefaultFIATCurrency
import com.ivy.legacy.utils.horizontalSwipeListener
import com.ivy.legacy.utils.rememberSwipeListenerState
import com.ivy.loans.ProgressBar
import com.ivy.loans.loan.Constants.SWIPE_HORIZONTAL_THRESHOLD
import com.ivy.loans.loan.data.DisplayLoan
import com.ivy.navigation.LoanDetailsScreen
import com.ivy.navigation.LoansScreen
import com.ivy.navigation.navigation
import com.ivy.ui.R
import com.ivy.ui.component.ActionChip
import com.ivy.ui.component.BarIconButton
import com.ivy.ui.component.ConnectedChoice
import com.ivy.ui.component.EmptyState
import com.ivy.ui.component.GroupedListArrangement
import com.ivy.ui.component.GroupedListItem
import com.ivy.ui.component.IconCircle
import com.ivy.ui.component.NumberHeader
import com.ivy.ui.component.OptionChip
import com.ivy.ui.component.PrimaryButton
import com.ivy.ui.component.WalletScaffold
import com.ivy.ui.component.isScrolledPast
import com.ivy.ui.motion.animatedLevel
import com.ivy.ui.rememberScrollPositionListState
import com.ivy.wallet.ui.theme.components.ReorderModalSingleType
import com.ivy.wallet.ui.theme.components.getCustomIconIdS
import com.ivy.wallet.ui.theme.modal.LoanModal
import java.time.Instant
import java.time.LocalDateTime
import kotlin.math.abs
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

@Composable
fun BoxWithConstraintsScope.LoansScreen(screen: LoansScreen) {
    val viewModel: LoanViewModel = viewModel()
    val state = viewModel.uiState()
    UI(
        state = state,
        onEventHandler = viewModel::onEvent
    )
}

@Composable
private fun BoxWithConstraintsScope.UI(
    state: LoanScreenState,
    onEventHandler: (LoanScreenEvent) -> Unit = {}
) {
    val nav = navigation()
    val tabLoans = if (state.selectedTab == LoanTab.PENDING) {
        state.pendingLoans
    } else {
        state.completedLoans
    }
    val allLoans = state.pendingLoans + state.completedLoans
    var pickedType by rememberSaveable { mutableStateOf<LoanType?>(null) }
    // Without a choice, open the side that has loans.
    val type = pickedType ?: if (
        allLoans.isNotEmpty() && allLoans.none { it.loan.type == LoanType.LEND }
    ) {
        LoanType.BORROW
    } else {
        LoanType.LEND
    }
    val loans = tabLoans.filter { it.loan.type == type }
    val emptyWithAction = !state.isLoading && loans.isEmpty() && state.selectedTab == LoanTab.PENDING

    val scrollState = rememberScrollPositionListState(
        key = "loans_lazy_column",
        initialFirstVisibleItemIndex = ivyWalletCtx()
            .loanListState?.firstVisibleItemIndex ?: 0,
        initialFirstVisibleItemScrollOffset = ivyWalletCtx()
            .loanListState?.firstVisibleItemScrollOffset ?: 0
    )

    WalletScaffold(
        title = stringResource(R.string.loans),
        onBack = { nav.back() },
        isScrolled = scrollState.isScrolledPast(),
        actions = {
            BarIconButton(
                icon = R.drawable.ic_reorder,
                contentDescription = stringResource(R.string.reorder),
                onClick = { onEventHandler(LoanScreenEvent.OnReOrderModalShow(show = true)) }
            )
            if (!emptyWithAction) {
                ActionChip(
                    text = stringResource(R.string.add),
                    icon = R.drawable.ic_add,
                    onClick = { onEventHandler(LoanScreenEvent.OnAddLoan(type)) }
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .horizontalSwipeListener(
                    sensitivity = SWIPE_HORIZONTAL_THRESHOLD,
                    state = rememberSwipeListenerState(),
                    onSwipeLeft = {
                        onEventHandler(LoanScreenEvent.OnTabChanged(LoanTab.COMPLETED))
                    },
                    onSwipeRight = {
                        onEventHandler(LoanScreenEvent.OnTabChanged(LoanTab.PENDING))
                    }
                ),
            state = scrollState,
            contentPadding = innerPadding + PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = GroupedListArrangement
        ) {
            item(key = "header", contentType = "header") {
                Header(
                    totals = openTotals(allLoans, type, state.baseCurrency),
                    type = type,
                    tab = state.selectedTab,
                    onTypeSelected = { pickedType = it },
                    onTabSelected = { onEventHandler(LoanScreenEvent.OnTabChanged(it)) }
                )
            }

            itemsIndexed(
                loans,
                key = { _, item -> item.loan.id },
                contentType = { _, _ -> "loan" }
            ) { index, item ->
                LoanRow(
                    modifier = Modifier
                        .animateItem(),
                    index = index,
                    count = loans.size,
                    displayLoan = item,
                    baseCurrency = state.baseCurrency,
                    onClick = { nav.navigateTo(LoanDetailsScreen(loanId = item.loan.id)) }
                )
            }

            if (loans.isEmpty() && !state.isLoading) {
                item(key = "empty_state") {
                    EmptyState(
                        icon = R.drawable.ic_custom_loan,
                        title = stringResource(R.string.no_loans),
                        text = stringResource(R.string.no_loans_description)
                    ) {
                        if (emptyWithAction) {
                            PrimaryButton(
                                text = stringResource(R.string.add_loan),
                                onClick = { onEventHandler(LoanScreenEvent.OnAddLoan(type)) }
                            )
                        }
                    }
                }
            }
        }
    }

    ReorderModalSingleType(
        visible = state.reorderModalVisible,
        initialItems = if (state.selectedTab == LoanTab.PENDING) state.pendingLoans else state.completedLoans,
        dismiss = {
            onEventHandler.invoke(LoanScreenEvent.OnReOrderModalShow(show = false))
        },
        onReordered = {
            onEventHandler.invoke(LoanScreenEvent.OnReordered(reorderedList = it))
        }
    ) { _, item ->
        Text(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 24.dp)
                .padding(vertical = 8.dp),
            text = item.loan.name,
            style = MaterialTheme.typography.rowTitle,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }

    if (state.loanModalData != null) {
        LoanModal(
            accounts = state.accounts,
            onCreateAccount = {
                onEventHandler.invoke(LoanScreenEvent.OnCreateAccount(accountData = it))
            },
            modal = state.loanModalData,
            onCreateLoan = {
                onEventHandler.invoke(LoanScreenEvent.OnLoanCreate(createLoanData = it))
            },
            onEditLoan = { _, _ -> },
            dismiss = {
                onEventHandler.invoke(LoanScreenEvent.OnLoanModalDismiss)
            },
            dateTime = state.dateTime,
            onSetDate = {
                onEventHandler.invoke(LoanScreenEvent.OnChangeDate)
            },
            onSetTime = {
                onEventHandler.invoke(LoanScreenEvent.OnChangeTime)
            }
        )
    }
}

@Composable
private fun Header(
    totals: List<Pair<String, Double>>,
    type: LoanType,
    tab: LoanTab,
    onTypeSelected: (LoanType) -> Unit,
    onTabSelected: (LoanTab) -> Unit
) {
    Column(modifier = Modifier.padding(bottom = 16.dp)) {
        ConnectedChoice(
            options = listOf(LoanType.LEND, LoanType.BORROW),
            selected = type,
            label = {
                stringResource(if (it == LoanType.LEND) R.string.lent else R.string.borrowed)
            },
            onSelect = onTypeSelected
        )

        val (mainCurrency, mainAmount) = totals.first()
        NumberHeader(
            modifier = Modifier.padding(top = 20.dp),
            label = stringResource(R.string.loans_still_open),
            number = mainAmount.format(mainCurrency),
            currency = mainCurrency
        )
        totals.drop(1).forEach { (currency, amount) ->
            FitAmountText(
                modifier = Modifier.padding(horizontal = 8.dp),
                text = "${amount.format(currency)} $currency",
                style = MaterialTheme.typography.pairNumber
            )
        }

        FlowRow(
            modifier = Modifier.padding(top = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OptionChip(
                modifier = Modifier.testTag("pending"),
                text = stringResource(R.string.loans_pending),
                isSelected = tab == LoanTab.PENDING,
                onClick = { onTabSelected(LoanTab.PENDING) }
            )
            OptionChip(
                modifier = Modifier.testTag("completed"),
                text = stringResource(R.string.loans_completed),
                isSelected = tab == LoanTab.COMPLETED,
                onClick = { onTabSelected(LoanTab.COMPLETED) }
            )
        }
    }
}

@Composable
private fun LoanRow(
    index: Int,
    count: Int,
    displayLoan: DisplayLoan,
    baseCurrency: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val loan = displayLoan.loan
    val currency = displayLoan.currencyCode ?: getDefaultFIATCurrency().currencyCode
    val leftToPay = displayLoan.loanTotalAmount - displayLoan.amountPaid
    val left = (if (leftToPay < 0) Minus else "") + abs(leftToPay).format(currency)

    GroupedListItem(
        modifier = modifier.testTag("loan_item"),
        index = index,
        count = count,
        onClick = onClick,
        leading = {
            IconCircle(icon = getCustomIconIdS(loan.icon, R.drawable.ic_custom_loan))
        },
        supporting = {
            Column(modifier = Modifier.fillMaxWidth()) {
                ProgressBar(
                    modifier = Modifier.padding(vertical = 6.dp),
                    level = animatedLevel("loan-${loan.id}", displayLoan.percentPaid.toFloat()),
                    color = userColor(Color(loan.color))
                )
                Text(
                    text = "${displayLoan.amountPaid.format(currency)} / " +
                        displayLoan.loanTotalAmount.format(currency),
                    style = MaterialTheme.typography.rowDetail.tabularNumbers()
                )
            }
        }
    ) {
        // An amount that does not fit next to the name goes below it
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(text = loan.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                modifier = Modifier
                    .weight(1f)
                    .width(IntrinsicSize.Max),
                text = if (currency == baseCurrency) left else "$left $currency",
                style = MaterialTheme.typography.rowAmount.tabularNumbers(),
                textAlign = TextAlign.End,
                maxLines = 1
            )
        }
    }
}

/** For Preview purpose **/
private val testDateTime = LocalDateTime.of(2023, 4, 20, 0, 35)

@Preview
@Composable
private fun Preview(theme: Theme = Theme.LIGHT, empty: Boolean = false) {
    val loanColor = MaterialTheme.colorScheme.tertiary.toArgb()
    val loans = listOf(
        previewLoan("Sari", loanColor, 750_000.0, 750_000.0),
        previewLoan("Andi", loanColor, 7_000_000.0, 2_500_000.0),
        previewLoan("Budi", loanColor, 1_000_000_000_000.0, 10_000.0),
        previewLoan("Uang muka kontrakan untuk teman serumah", loanColor, 900_000.0, 720_000.0),
    ).filterNot { empty }
    val state = LoanScreenState(
        isLoading = false,
        baseCurrency = "IDR",
        selectedTab = LoanTab.PENDING,
        completedLoans = loans.filter { it.percentPaid >= 1 }.toImmutableList(),
        pendingLoans = loans.filter { it.percentPaid < 1 }.toImmutableList(),
        accounts = persistentListOf(),
        loanModalData = null,
        reorderModalVisible = false,
        selectedAccount = null,
        paidOffLoanVisibility = true,
        dateTime = Instant.now()
    )
    IvyWalletPreview(theme) {
        UI(
            state = state
        ) {}
    }
}

/** For screenshot testing */
@Composable
fun LoanScreenUiTest(isDark: Boolean, empty: Boolean = false) {
    val theme = when (isDark) {
        true -> Theme.DARK
        false -> Theme.LIGHT
    }
    Preview(theme, empty)
}

private fun previewLoan(name: String, color: Int, total: Double, paid: Double) = DisplayLoan(
    loan = Loan(
        name = name,
        icon = "bank",
        color = color,
        amount = total,
        type = LoanType.LEND,
        dateTime = testDateTime
    ),
    loanTotalAmount = total,
    amountPaid = paid,
    currencyCode = "IDR",
    percentPaid = paid / total
)
