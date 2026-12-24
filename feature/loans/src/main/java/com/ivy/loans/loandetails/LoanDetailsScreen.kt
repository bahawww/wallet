package com.ivy.loans.loandetails

import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.base.legacy.Theme
import com.ivy.base.model.LoanRecordType
import com.ivy.data.model.LoanType
import com.ivy.design.api.LocalTimeFormatter
import com.ivy.design.l0_system.toComposeColor
import com.ivy.design.system.FitAmountText
import com.ivy.design.system.OnUserColor
import com.ivy.design.system.heroAccent
import com.ivy.design.system.income
import com.ivy.design.system.userColor
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.datamodel.Loan
import com.ivy.legacy.datamodel.LoanRecord
import com.ivy.legacy.ui.component.AccountIcon
import com.ivy.legacy.utils.format
import com.ivy.legacy.utils.formatNicely
import com.ivy.loans.loan.data.DisplayLoanRecord
import com.ivy.loans.loandetails.events.DeleteLoanModalEvent
import com.ivy.loans.loandetails.events.LoanDetailsScreenEvent
import com.ivy.loans.loandetails.events.LoanModalEvent
import com.ivy.loans.loandetails.events.LoanRecordModalEvent
import com.ivy.navigation.LoanDetailsScreen
import com.ivy.navigation.TransactionsScreen
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.component.AmountHero
import com.ivy.ui.component.EmptyState
import com.ivy.ui.component.GroupedListArrangement
import com.ivy.ui.component.GroupedListItem
import com.ivy.ui.component.IconShapes
import com.ivy.ui.component.LoadingState
import com.ivy.ui.component.ShapedIcon
import com.ivy.ui.component.WalletScaffold
import com.ivy.ui.motion.animatedLevel
import com.ivy.ui.time.TimeFormatter
import com.ivy.wallet.ui.theme.components.getCustomIconIdS
import com.ivy.wallet.ui.theme.components.DeleteButton
import com.ivy.wallet.ui.theme.modal.DeleteModal
import com.ivy.wallet.ui.theme.modal.LoanModal
import com.ivy.wallet.ui.theme.modal.LoanRecordModal
import com.ivy.wallet.ui.theme.modal.ProgressModal
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.UUID
import kotlinx.collections.immutable.persistentListOf

@Composable
fun BoxWithConstraintsScope.LoanDetailsScreen(screen: LoanDetailsScreen) {
    val model: LoanDetailsViewModel = screenScopedViewModel()
    val viewModel = remember(screen) { model.apply { open(screen) } }
    val state = viewModel.uiState()

    UI(
        state = state,
        onEventHandler = viewModel::onEvent
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BoxWithConstraintsScope.UI(
    state: LoanDetailsScreenState,
    onEventHandler: (LoanDetailsScreenEvent) -> Unit = {}
) {
    val nav = navigation()
    val loan = state.loan

    WalletScaffold(
        title = loan?.name.orEmpty(),
        onBack = { nav.back() },
        actions = {
            if (loan != null) {
                IconButton(
                    shapes = IconButtonDefaults.shapes(),
                    onClick = { onEventHandler(LoanDetailsScreenEvent.OnEditLoanClick) }
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_edit),
                        contentDescription = stringResource(R.string.edit)
                    )
                }
                DeleteButton {
                    onEventHandler(
                        DeleteLoanModalEvent.OnDismissDeleteLoan(isDeleteModalVisible = true)
                    )
                }
            }
        },
        floatingActionButton = {
            if (loan != null) {
                ExtendedFloatingActionButton(
                    onClick = { onEventHandler(LoanDetailsScreenEvent.OnAddRecord) },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = stringResource(R.string.add_record)
                        )
                    },
                    text = { Text(text = stringResource(R.string.add_record)) }
                )
            }
        }
    ) { innerPadding ->
        if (loan == null) {
            LoadingState(Modifier.padding(innerPadding))
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = innerPadding +
                        PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = GroupedListArrangement
            ) {
                item(key = "hero") {
                    LoanHero(state = state, loan = loan)
                }

                loanStats(
                    state = state,
                    onAmountClick = { onEventHandler(LoanDetailsScreenEvent.OnAmountClick) },
                    onAccountClick = { account ->
                        nav.navigateTo(
                            TransactionsScreen(accountId = account.id, categoryId = null)
                        )
                    }
                )

                item(key = "records_gap") {
                    Spacer(Modifier.height(24.dp))
                }

                // The starting record is always the last row of the group.
                val count = state.displayLoanRecords.size + 1
                itemsIndexed(
                    state.displayLoanRecords,
                    key = { _, item -> item.loanRecord.id }
                ) { index, item ->
                    LoanRecordRow(
                        modifier = Modifier.animateItem(),
                        index = index,
                        count = count,
                        loan = loan,
                        record = item,
                        onClick = {
                            onEventHandler(LoanRecordModalEvent.OnClickLoanRecord(item))
                        }
                    )
                }

                item(key = "initial_record") {
                    InitialRecordRow(
                        index = count - 1,
                        count = count,
                        loan = loan,
                        currency = state.baseCurrency,
                        onClick = { onEventHandler(LoanDetailsScreenEvent.OnEditLoanClick) }
                    )
                }

                if (state.displayLoanRecords.isEmpty()) {
                    item(key = "empty_state") {
                        EmptyState(
                            icon = R.drawable.ic_notransactions,
                            title = stringResource(R.string.no_records),
                            text = stringResource(R.string.no_records_for_the_loan)
                        )
                    }
                }
            }
        }
    }

    LoanModal(
        modal = state.loanModalData, onCreateLoan = {
        // do nothing
    }, onEditLoan = { loan, createLoanTransaction ->
        onEventHandler.invoke(LoanModalEvent.OnEditLoanModal(loan, createLoanTransaction))
    }, dismiss = {
        onEventHandler.invoke(LoanModalEvent.OnDismissLoanModal)
    }, onCreateAccount = { createAccountData ->
        onEventHandler.invoke(LoanDetailsScreenEvent.OnCreateAccount(createAccountData))
    }, accounts = state.accounts, onPerformCalculations = {
        onEventHandler.invoke(LoanModalEvent.PerformCalculation)
    }, dateTime = state.dateTime,
        onSetDate = {
            onEventHandler.invoke(LoanModalEvent.OnChangeDate)
        },
        onSetTime = {
            onEventHandler.invoke(LoanModalEvent.OnChangeTime)
        },
    )

    LoanRecordModal(
        modal = state.loanRecordModalData, onCreate = {
        onEventHandler.invoke(LoanRecordModalEvent.OnCreateLoanRecord(it))
    }, onEdit = {
        onEventHandler.invoke(LoanRecordModalEvent.OnEditLoanRecord(it))
    }, onDelete = { loanRecord ->
        onEventHandler.invoke(LoanRecordModalEvent.OnDeleteLoanRecord(loanRecord))
    }, accounts = state.accounts, dismiss = {
        onEventHandler.invoke(LoanRecordModalEvent.OnDismissLoanRecord)
    }, onCreateAccount = { createAccountData ->
        onEventHandler.invoke(LoanDetailsScreenEvent.OnCreateAccount(createAccountData))
    },
        dateTime = state.dateTime,
        onSetDate = {
            onEventHandler.invoke(LoanRecordModalEvent.OnChangeDate)
        },
        onSetTime = {
            onEventHandler.invoke(LoanRecordModalEvent.OnChangeTime)
        },
    )

    DeleteModal(
        visible = state.isDeleteModalVisible,
        title = stringResource(R.string.confirm_deletion),
        description = stringResource(R.string.loan_confirm_deletion_description),
        dismiss = {
            onEventHandler.invoke(DeleteLoanModalEvent.OnDismissDeleteLoan(isDeleteModalVisible = false))
        }
    ) {
        onEventHandler.invoke(DeleteLoanModalEvent.OnDeleteLoan)
    }

    ProgressModal(
        title = stringResource(R.string.confirm_account_change),
        description = stringResource(R.string.confirm_account_loan_change),
        visible = state.waitModalVisible
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LoanHero(state: LoanDetailsScreenState, loan: Loan) {
    val currency = state.baseCurrency
    val percentPaid = percentOf(state.amountPaid, state.loanTotalAmount)
    val left = state.loanTotalAmount - state.amountPaid
    val level = animatedLevel("loan-hero-${loan.id}", percentPaid.toFloat())

    AmountHero(
        modifier = Modifier
            .padding(bottom = 16.dp)
            .testTag("left_to_pay"),
        label = stringResource(R.string.loans_still_open),
        amount = "${left.format(currency)} $currency"
    ) {
        Text(
            text = listOfNotNull(loan.typeText(), loan.dateTime?.formatNicely())
                .joinToString(" · "),
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.height(12.dp))
        LinearWavyProgressIndicator(
            progress = level,
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.heroAccent,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            waveSpeed = 0.dp
        )
        Spacer(Modifier.height(8.dp))
        Text(
            modifier = Modifier.testTag("percent_paid"),
            text = "${percentPaid.times(100).format(2)}%",
            style = MaterialTheme.typography.labelLarge
        )
    }
}

/** Paid, total, interest and the account of the loan, as one group. */
private fun LazyListScope.loanStats(
    state: LoanDetailsScreenState,
    onAmountClick: () -> Unit,
    onAccountClick: (Account) -> Unit
) {
    val currency = state.baseCurrency
    val account = state.selectedLoanAccount
    val hasInterest = state.loanAmountPaid != 0.0
    val count = 2 + (if (hasInterest) 1 else 0) + (if (account != null) 1 else 0)

    item(key = "paid") {
        StatRow(
            index = 0,
            count = count,
            label = stringResource(R.string.paid),
            value = "${state.amountPaid.format(currency)} $currency",
            valueTag = "amount_paid"
        )
    }
    item(key = "total") {
        StatRow(
            index = 1,
            count = count,
            label = stringResource(R.string.loan_amount),
            value = "${state.loanTotalAmount.format(currency)} $currency",
            valueTag = "loan_amount",
            onClick = onAmountClick
        )
    }
    if (hasInterest) {
        item(key = "interest") {
            val percent = percentOf(state.loanAmountPaid, state.loanTotalAmount)
            StatRow(
                index = 2,
                count = count,
                label = stringResource(R.string.loan_interest),
                value = stringResource(
                    R.string.interest_paid,
                    state.loanAmountPaid.format(currency),
                    currency
                ),
                valueTag = "interest_paid"
            ) {
                Text(
                    modifier = Modifier.testTag("loan_interest_percent_paid"),
                    text = "${percent.times(100).format(2)}%",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
    if (account != null) {
        item(key = "account") {
            GroupedListItem(
                index = count - 1,
                count = count,
                onClick = { onAccountClick(account) },
                leading = {
                    AccountIcon(iconName = account.icon, color = account.color.toComposeColor())
                },
                overline = { Text(text = stringResource(R.string.associated_account)) }
            ) {
                Text(text = account.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StatRow(
    index: Int,
    count: Int,
    label: String,
    value: String,
    valueTag: String,
    onClick: () -> Unit = {},
    supporting: (@Composable () -> Unit)? = null
) {
    GroupedListItem(
        index = index,
        count = count,
        onClick = onClick,
        overline = { Text(text = label) },
        supporting = supporting
    ) {
        FitAmountText(
            modifier = Modifier.testTag(valueTag),
            text = value,
            style = MaterialTheme.typography.titleMediumEmphasized
        )
    }
}

@Composable
private fun LoanRecordRow(
    index: Int,
    count: Int,
    loan: Loan,
    record: DisplayLoanRecord,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val timeFormatter = LocalTimeFormatter.current
    val nav = navigation()
    val loanRecord = record.loanRecord
    val increases = loanRecord.loanRecordType == LoanRecordType.INCREASE
    val date = with(timeFormatter) {
        loanRecord.dateTime.formatLocal(
            TimeFormatter.Style.DateAndTime(includeWeekDay = true)
        )
    }
    val interest = if (loanRecord.interest) stringResource(R.string.interest) else null

    RecordRow(
        modifier = modifier,
        index = index,
        count = count,
        // A lender gets money back when the loan shrinks, a borrower gets it when it grows.
        isIncome = (loan.type == LoanType.BORROW) == increases,
        amount = loanRecord.amount,
        currency = record.loanRecordCurrencyCode,
        onClick = onClick
    ) {
        Text(text = listOfNotNull(date, interest).joinToString(" · "))
        loanRecord.convertedAmount?.let {
            Text(text = "${it.format(record.loanCurrencyCode)} ${record.loanCurrencyCode}")
        }
        loanRecord.note?.takeIf { it.isNotBlank() }?.let {
            Text(text = it, color = MaterialTheme.colorScheme.onSurface)
        }
        record.account?.let { account ->
            AssistChip(
                onClick = {
                    nav.navigateTo(
                        TransactionsScreen(accountId = account.id, categoryId = null)
                    )
                },
                label = {
                    Text(text = account.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                leadingIcon = {
                    Icon(
                        painter = painterResource(
                            getCustomIconIdS(
                                iconName = account.icon,
                                defaultIcon = R.drawable.ic_custom_account_s
                            )
                        ),
                        contentDescription = null,
                        modifier = Modifier.size(AssistChipDefaults.IconSize)
                    )
                }
            )
        }
    }
}

@Composable
private fun InitialRecordRow(
    index: Int,
    count: Int,
    loan: Loan,
    currency: String,
    onClick: () -> Unit
) {
    val timeFormatter = LocalTimeFormatter.current

    RecordRow(
        index = index,
        count = count,
        isIncome = loan.type == LoanType.BORROW,
        amount = loan.amount,
        currency = currency,
        onClick = onClick
    ) {
        val date = loan.dateTime?.let {
            with(timeFormatter) {
                it.format(TimeFormatter.Style.DateAndTime(includeWeekDay = true))
            }
        }
        Text(
            text = listOfNotNull(stringResource(R.string.initial_loan_record), date)
                .joinToString(" · ")
        )
        loan.note?.takeIf { it.isNotBlank() }?.let {
            Text(text = it, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RecordRow(
    index: Int,
    count: Int,
    isIncome: Boolean,
    amount: Double,
    currency: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    details: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme

    GroupedListItem(
        modifier = modifier.testTag("loan_record_item"),
        index = index,
        count = count,
        onClick = onClick,
        leading = {
            ShapedIcon(
                icon = if (isIncome) R.drawable.ic_income else R.drawable.ic_expense,
                shape = IconShapes.category,
                containerColor = userColor(if (isIncome) colors.income else colors.outline),
                contentColor = OnUserColor
            )
        },
        supporting = { Column(content = details) }
    ) {
        FitAmountText(
            modifier = Modifier.testTag("amount_currency_b1"),
            text = "${if (isIncome) "+" else ""}${amount.format(currency)} $currency",
            style = MaterialTheme.typography.titleMediumEmphasized,
            color = if (isIncome) colors.income else colors.onSurface
        )
    }
}

@Composable
private fun Loan.typeText(): String =
    stringResource(if (type == LoanType.BORROW) R.string.borrowed else R.string.lent)

private fun percentOf(part: Double, total: Double): Double =
    if (total != 0.0) part / total else 0.0

/** For Preview purpose **/
private val testDateTime = LocalDateTime.of(2023, 4, 27, 0, 35)

@Preview
@Composable
private fun Preview_Empty() {
    IvyWalletPreview {
        UI(
            LoanDetailsScreenState(
                baseCurrency = "BGN",
                loan = Loan(
                    name = "Loan 1",
                    amount = 4023.54,
                    color = MaterialTheme.colorScheme.error.toArgb(),
                    type = LoanType.LEND,
                    dateTime = LocalDateTime.now()
                ),
                displayLoanRecords = persistentListOf(),
                amountPaid = 3821.00,
                loanTotalAmount = 4023.54,
                loanAmountPaid = 100.0,
                accounts = persistentListOf(),
                selectedLoanAccount = null,
                createLoanTransaction = false,
                isDeleteModalVisible = false,
                loanModalData = null,
                loanRecordModalData = null,
                waitModalVisible = false,
                dateTime = Instant.now()
            )
        ) {}
    }
}

@Preview
@Composable
private fun Preview_Records(theme: Theme = Theme.LIGHT) {
    IvyWalletPreview(theme) {
        UI(
            LoanDetailsScreenState(
                baseCurrency = "BGN",
                loan = Loan(
                    name = "Loan 1",
                    amount = 4023.54,
                    color = MaterialTheme.colorScheme.error.toArgb(),
                    type = LoanType.LEND,
                    dateTime = testDateTime,
                ),
                displayLoanRecords = persistentListOf(
                    DisplayLoanRecord(
                        LoanRecord(
                            amount = 123.45,
                            dateTime = testDateTime.minusDays(1).toInstant(ZoneOffset.UTC),
                            note = "Cash at dinner",
                            loanId = UUID.randomUUID(),
                            loanRecordType = LoanRecordType.INCREASE
                        ),
                        loanRecordCurrencyCode = "BGN"
                    ),
                    DisplayLoanRecord(
                        LoanRecord(
                            amount = 0.50,
                            dateTime = testDateTime.minusYears(1).toInstant(ZoneOffset.UTC),
                            loanId = UUID.randomUUID(),
                            loanRecordType = LoanRecordType.DECREASE
                        ),
                        loanRecordCurrencyCode = "BGN"
                    ),
                    DisplayLoanRecord(
                        LoanRecord(
                            amount = 1000.00,
                            dateTime = testDateTime.minusMonths(1).toInstant(ZoneOffset.UTC),
                            note = "Revolut",
                            loanId = UUID.randomUUID(),
                            loanRecordType = LoanRecordType.INCREASE
                        ),
                        loanRecordCurrencyCode = "BGN"
                    ),
                ),
                loanTotalAmount = 4023.54,
                amountPaid = 3821.00,
                loanAmountPaid = 100.0,
                accounts = persistentListOf(),
                selectedLoanAccount = null,
                createLoanTransaction = false,
                isDeleteModalVisible = false,
                loanModalData = null,
                loanRecordModalData = null,
                waitModalVisible = false,
                dateTime = Instant.now()
            )
        ) {}
    }
}

/** For screenshot testing */
@Composable
fun LoanDetailScreenUiTest(isDark: Boolean) {
    val theme = when (isDark) {
        true -> Theme.DARK
        false -> Theme.LIGHT
    }
    Preview_Records(theme)
}
