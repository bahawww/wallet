package com.ivy.loans.loan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ivy.base.legacy.Theme
import com.ivy.data.model.LoanType
import com.ivy.design.l0_system.toComposeColor
import com.ivy.design.system.FitAmountText
import com.ivy.design.system.OnUserColor
import com.ivy.design.system.tabularNumbers
import com.ivy.design.system.userColor
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.datamodel.Loan
import com.ivy.legacy.ivyWalletCtx
import com.ivy.legacy.utils.format
import com.ivy.legacy.utils.getDefaultFIATCurrency
import com.ivy.legacy.utils.horizontalSwipeListener
import com.ivy.legacy.utils.rememberSwipeListenerState
import com.ivy.loans.loan.Constants.SWIPE_HORIZONTAL_THRESHOLD
import com.ivy.loans.loan.data.DisplayLoan
import com.ivy.navigation.LoanDetailsScreen
import com.ivy.navigation.LoansScreen
import com.ivy.navigation.navigation
import com.ivy.ui.R
import com.ivy.ui.component.AmountHero
import com.ivy.ui.component.ConnectedChoice
import com.ivy.ui.component.EmptyState
import com.ivy.ui.component.GroupedListArrangement
import com.ivy.ui.component.GroupedListItem
import com.ivy.ui.component.ShapedIcon
import com.ivy.ui.component.WalletScaffold
import com.ivy.ui.motion.ContainerKeys
import com.ivy.ui.motion.animatedLevel
import com.ivy.ui.motion.containerTransform
import com.ivy.ui.rememberScrollPositionListState
import com.ivy.wallet.ui.theme.components.ReorderModalSingleType
import com.ivy.wallet.ui.theme.components.getCustomIconIdS
import com.ivy.wallet.ui.theme.modal.LoanModal
import java.time.Instant
import java.time.LocalDateTime
import kotlin.math.roundToInt
import kotlinx.collections.immutable.persistentListOf

@Composable
fun BoxWithConstraintsScope.LoansScreen(screen: LoansScreen) {
    val viewModel: LoanViewModel = viewModel()
    val state = viewModel.uiState()
    UI(
        state = state,
        onEventHandler = viewModel::onEvent
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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

    WalletScaffold(
        title = stringResource(R.string.loans),
        onBack = { nav.back() },
        actions = {
            IconButton(
                shapes = IconButtonDefaults.shapes(),
                onClick = { onEventHandler(LoanScreenEvent.OnReOrderModalShow(show = true)) }
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_reorder),
                    contentDescription = stringResource(R.string.reorder)
                )
            }
        },
        floatingActionButton = {
            if (!emptyWithAction) {
                ExtendedFloatingActionButton(
                    onClick = { onEventHandler(LoanScreenEvent.OnAddLoan(type)) },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = stringResource(R.string.add_loan)
                        )
                    },
                    text = { Text(text = stringResource(R.string.add_loan)) }
                )
            }
        }
    ) { innerPadding ->
        val scrollState = rememberScrollPositionListState(
            key = "loans_lazy_column",
            initialFirstVisibleItemIndex = ivyWalletCtx()
                .loanListState?.firstVisibleItemIndex ?: 0,
            initialFirstVisibleItemScrollOffset = ivyWalletCtx()
                .loanListState?.firstVisibleItemScrollOffset ?: 0
        )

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
            contentPadding = innerPadding +
                    PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = GroupedListArrangement
        ) {
            item(key = "header") {
                Header(
                    totals = openTotals(allLoans, type, state.baseCurrency),
                    type = type,
                    tab = state.selectedTab,
                    onTypeSelected = { pickedType = it },
                    onTabSelected = { onEventHandler(LoanScreenEvent.OnTabChanged(it)) }
                )
            }

            itemsIndexed(loans, key = { _, item -> item.loan.id }) { index, item ->
                LoanRow(
                    modifier = Modifier
                        .animateItem()
                        .containerTransform(
                            key = ContainerKeys.loan(item.loan.id),
                            shape = ListItemDefaults.segmentedShapes(index, loans.size).shape
                        ),
                    index = index,
                    count = loans.size,
                    displayLoan = item,
                    onClick = { nav.navigateTo(LoanDetailsScreen(loanId = item.loan.id)) }
                )
            }

            if (loans.isEmpty() && !state.isLoading) {
                item(key = "empty_state") {
                    EmptyState(
                        icon = R.drawable.ic_custom_loan_l,
                        title = stringResource(R.string.no_loans),
                        text = stringResource(R.string.no_loans_description)
                    ) {
                        if (emptyWithAction) {
                            Button(
                                onClick = { onEventHandler(LoanScreenEvent.OnAddLoan(type)) },
                                shapes = ButtonDefaults.shapes()
                            ) {
                                Text(text = stringResource(R.string.add_loan))
                            }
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
            style = MaterialTheme.typography.bodyLarge,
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
    Column(modifier = Modifier.padding(bottom = 8.dp)) {
        ConnectedChoice(
            options = listOf(LoanType.LEND, LoanType.BORROW),
            selected = type,
            label = {
                stringResource(if (it == LoanType.LEND) R.string.lent else R.string.borrowed)
            },
            onSelect = onTypeSelected
        )

        Spacer(Modifier.height(12.dp))

        val (mainCurrency, mainAmount) = totals.first()
        AmountHero(
            label = stringResource(R.string.loans_still_open),
            amount = "${mainAmount.format(mainCurrency)} $mainCurrency"
        ) {
            totals.drop(1).forEach { (currency, amount) ->
                FitAmountText(
                    text = "${amount.format(currency)} $currency",
                    style = MaterialTheme.typography.titleLarge
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                modifier = Modifier.testTag("pending"),
                selected = tab == LoanTab.PENDING,
                onClick = { onTabSelected(LoanTab.PENDING) },
                label = { Text(text = stringResource(R.string.loans_pending)) }
            )
            FilterChip(
                modifier = Modifier.testTag("completed"),
                selected = tab == LoanTab.COMPLETED,
                onClick = { onTabSelected(LoanTab.COMPLETED) },
                label = { Text(text = stringResource(R.string.loans_completed)) }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LoanRow(
    index: Int,
    count: Int,
    displayLoan: DisplayLoan,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val loan = displayLoan.loan
    val currency = displayLoan.currencyCode ?: getDefaultFIATCurrency().currencyCode
    val leftToPay = displayLoan.loanTotalAmount - displayLoan.amountPaid
    val color = loan.color.toComposeColor()

    val level = animatedLevel("loan-${loan.id}", displayLoan.percentPaid.toFloat())

    GroupedListItem(
        modifier = modifier.testTag("loan_item"),
        index = index,
        count = count,
        onClick = onClick,
        leading = {
            ShapedIcon(
                icon = getCustomIconIdS(loan.icon, R.drawable.ic_custom_loan_s),
                containerColor = userColor(color),
                contentColor = OnUserColor
            )
        },
        supporting = {
            Column(modifier = Modifier.fillMaxWidth()) {
                FitAmountText(
                    text = stringResource(R.string.left_to_pay, leftToPay.format(currency), currency),
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LinearWavyProgressIndicator(
                        progress = level,
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 8.dp),
                        waveSpeed = 0.dp
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = "${(displayLoan.percentPaid * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                Text(
                    text = displayLoan.formattedDisplayText,
                    style = MaterialTheme.typography.bodyMedium.tabularNumbers()
                )
            }
        }
    ) {
        Text(
            text = loan.name,
            style = MaterialTheme.typography.bodyLargeEmphasized,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** For Preview purpose **/
private val testDateTime = LocalDateTime.of(2023, 4, 20, 0, 35)

@Preview
@Composable
private fun Preview(theme: Theme = Theme.LIGHT) {
    val loanColor = MaterialTheme.colorScheme.tertiary.toArgb()
    val state = LoanScreenState(
                    isLoading = false,
        baseCurrency = "BGN",
        selectedTab = LoanTab.PENDING,
        completedLoans = persistentListOf(
            DisplayLoan(
                loan = Loan(
                    name = "Loan 3",
                    icon = "bank",
                    color = loanColor,
                    amount = 7000.0,
                    type = LoanType.LEND,
                    dateTime = testDateTime
                ),
                loanTotalAmount = 7000.0,
                amountPaid = 8000.0,
                percentPaid = 0.8
            ),
        ),
        pendingLoans = persistentListOf(
            previewLoan("Car loan for my brother", loanColor, 7000.0, 2500.0),
            previewLoan("Alex", loanColor, 1_000_000_000_000.0, 10.0),
            previewLoan("Rent deposit that I paid for the flat mates", loanColor, 900.0, 720.0),
        ),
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
fun LoanScreenUiTest(isDark: Boolean) {
    val theme = when (isDark) {
        true -> Theme.DARK
        false -> Theme.LIGHT
    }
    Preview(theme)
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
    currencyCode = "BGN",
    formattedDisplayText = "${paid.format("BGN")} BGN / ${total.format("BGN")} BGN",
    percentPaid = paid / total
)
