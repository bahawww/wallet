package com.ivy.loans.loandetails

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.base.legacy.Theme
import com.ivy.base.model.LoanRecordType
import com.ivy.data.model.LoanType
import com.ivy.design.api.LocalTimeConverter
import com.ivy.design.system.income
import com.ivy.design.system.rowAmount
import com.ivy.design.system.rowDetail
import com.ivy.design.system.spending
import com.ivy.design.system.tabularNumbers
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.datamodel.Loan
import com.ivy.legacy.datamodel.LoanRecord
import com.ivy.legacy.ui.component.transaction.Minus
import com.ivy.legacy.ui.component.transaction.shortDate
import com.ivy.legacy.utils.dateNowLocal
import com.ivy.legacy.utils.format
import com.ivy.loans.ProgressBar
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
import com.ivy.ui.component.ActionChip
import com.ivy.ui.component.BarIconButton
import com.ivy.ui.component.GroupTitle
import com.ivy.ui.component.GroupedListArrangement
import com.ivy.ui.component.GroupedListItem
import com.ivy.ui.component.IconCircle
import com.ivy.ui.component.LoadingState
import com.ivy.ui.component.NeutralButton
import com.ivy.ui.component.NumberHeader
import com.ivy.ui.component.WalletScaffold
import com.ivy.ui.motion.animatedLevel
import com.ivy.wallet.ui.theme.modal.DeleteModal
import com.ivy.wallet.ui.theme.modal.LoanModal
import com.ivy.wallet.ui.theme.modal.LoanRecordModal
import com.ivy.wallet.ui.theme.modal.ProgressModal
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.UUID
import kotlin.math.abs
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
                BarIconButton(
                    icon = R.drawable.ic_pencil,
                    contentDescription = stringResource(R.string.edit),
                    onClick = { onEventHandler(LoanDetailsScreenEvent.OnEditLoanClick) }
                )
                ActionChip(
                    text = stringResource(R.string.add),
                    icon = R.drawable.ic_add,
                    onClick = { onEventHandler(LoanDetailsScreenEvent.OnAddRecord) }
                )
            }
        }
    ) { innerPadding ->
        if (loan == null) {
            LoadingState(Modifier.padding(innerPadding))
        } else {
            LoanContent(
                state = state,
                loan = loan,
                contentPadding = innerPadding + PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
                onEvent = onEventHandler
            )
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

@Composable
private fun LoanContent(
    state: LoanDetailsScreenState,
    loan: Loan,
    contentPadding: PaddingValues,
    onEvent: (LoanDetailsScreenEvent) -> Unit,
) {
    val nav = navigation()
    val timeConverter = LocalTimeConverter.current
    val openAccount = { account: Account ->
        nav.navigateTo(TransactionsScreen(accountId = account.id, categoryId = null))
    }
    val days = remember(state.displayLoanRecords, loan.dateTime, timeConverter) {
        recordDays(state.displayLoanRecords, loan.dateTime?.toLocalDate()) {
            with(timeConverter) { it.toLocalDateTime().toLocalDate() }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = GroupedListArrangement
    ) {
        item(key = "header", contentType = "header") {
            LoanHeader(state = state, loan = loan)
        }

        loanStats(
            state = state,
            onAmountClick = { onEvent(LoanDetailsScreenEvent.OnAmountClick) },
            onAccountClick = openAccount
        )

        days.forEach { day ->
            item(key = "day-${day.date}", contentType = "day") {
                DayTitle(day.date)
            }
            itemsIndexed(
                day.entries,
                key = { _, entry -> entry.record?.loanRecord?.id ?: "initial_record" },
                contentType = { _, _ -> "record" }
            ) { index, entry ->
                val record = entry.record
                if (record == null) {
                    InitialRecordRow(
                        index = index,
                        count = day.entries.size,
                        loan = loan,
                        currency = state.baseCurrency,
                        onClick = { onEvent(LoanDetailsScreenEvent.OnEditLoanClick) }
                    )
                } else {
                    LoanRecordRow(
                        modifier = Modifier.animateItem(),
                        index = index,
                        count = day.entries.size,
                        loan = loan,
                        currency = state.baseCurrency,
                        record = record,
                        onClick = { onEvent(LoanRecordModalEvent.OnClickLoanRecord(record)) },
                        onAccountClick = openAccount
                    )
                }
            }
        }

        item(key = "delete", contentType = "delete") {
            NeutralButton(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 26.dp)
                    .testTag("delete_button"),
                text = stringResource(R.string.delete),
                icon = R.drawable.ic_delete,
                contentColor = MaterialTheme.colorScheme.error,
                onClick = {
                    onEvent(DeleteLoanModalEvent.OnDismissDeleteLoan(isDeleteModalVisible = true))
                }
            )
        }
    }
}

@Composable
private fun LoanHeader(state: LoanDetailsScreenState, loan: Loan) {
    val currency = state.baseCurrency
    val percentPaid = percentOf(state.amountPaid, state.loanTotalAmount)
    val left = state.loanTotalAmount - state.amountPaid
    val type = stringResource(
        if (loan.type == LoanType.BORROW) R.string.borrowed else R.string.lent
    )

    Column(modifier = Modifier.padding(top = 8.dp, bottom = 20.dp)) {
        NumberHeader(
            modifier = Modifier.testTag("left_to_pay"),
            label = "$type · ${stringResource(R.string.loans_still_open)}",
            number = (if (left < 0) Minus else "") + abs(left).format(currency),
            currency = currency
        )
        Column(modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp)) {
            ProgressBar(
                level = animatedLevel("loan-hero-${loan.id}", percentPaid.toFloat()),
                color = MaterialTheme.colorScheme.spending
            )
            Text(
                modifier = Modifier
                    .padding(top = 8.dp)
                    .testTag("percent_paid"),
                text = "${percentPaid.times(100).format(2)}%",
                style = MaterialTheme.typography.rowDetail.tabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Paid, total, interest and the account of the loan, as one card. */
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
            value = state.amountPaid.format(currency),
            valueTag = "amount_paid"
        )
    }
    item(key = "total") {
        StatRow(
            index = 1,
            count = count,
            label = stringResource(R.string.loan_amount),
            value = state.loanTotalAmount.format(currency),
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
                value = state.loanAmountPaid.format(currency),
                valueTag = "interest_paid"
            ) {
                Text(
                    modifier = Modifier.testTag("loan_interest_percent_paid"),
                    text = "${percent.times(100).format(2)}%"
                )
            }
        }
    }
    if (account != null) {
        item(key = "account") {
            StatRow(
                index = count - 1,
                count = count,
                label = stringResource(R.string.associated_account),
                value = account.name,
                valueTag = "associated_account",
                onClick = { onAccountClick(account) }
            )
        }
    }
}

@Composable
private fun StatRow(
    index: Int,
    count: Int,
    label: String,
    value: String,
    valueTag: String,
    onClick: (() -> Unit)? = null,
    supporting: (@Composable () -> Unit)? = null
) {
    GroupedListItem(
        index = index,
        count = count,
        onClick = onClick,
        supporting = supporting,
        trailing = {
            if (onClick != null) {
                Icon(
                    modifier = Modifier.size(20.dp),
                    painter = painterResource(R.drawable.ic_chevron_right),
                    contentDescription = null
                )
            } else {
                // Keeps the values of the card in one column
                Spacer(Modifier.size(20.dp))
            }
        }
    ) {
        TitleAndAmount(title = label, amount = value, amountModifier = Modifier.testTag(valueTag))
    }
}

/** An amount that does not fit next to the title goes below it. */
@Composable
private fun TitleAndAmount(
    title: String,
    amount: String,
    modifier: Modifier = Modifier,
    amountModifier: Modifier = Modifier,
    amountColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    FlowRow(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(text = title, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(
            modifier = amountModifier
                .weight(1f)
                .width(IntrinsicSize.Max),
            text = amount,
            style = MaterialTheme.typography.rowAmount.tabularNumbers(),
            color = amountColor,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DayTitle(date: LocalDate?) {
    if (date == null) {
        Spacer(Modifier.height(26.dp))
        return
    }
    val today = dateNowLocal()
    GroupTitle(
        text = when (date) {
            today -> stringResource(R.string.today)
            today.minusDays(1) -> stringResource(R.string.yesterday)
            else -> date.format(shortDate(weekday = true, year = date.year != today.year))
        }
    )
}

@Composable
private fun LoanRecordRow(
    index: Int,
    count: Int,
    loan: Loan,
    currency: String,
    record: DisplayLoanRecord,
    onClick: () -> Unit,
    onAccountClick: (Account) -> Unit,
    modifier: Modifier = Modifier,
) {
    val loanRecord = record.loanRecord
    val increases = loanRecord.loanRecordType == LoanRecordType.INCREASE
    val account = record.account
    val title = loanRecord.note?.takeIf { it.isNotBlank() }
        ?: stringResource(if (increases) R.string.loan_record_increase else R.string.paid)
    val details = listOfNotNull(
        stringResource(R.string.interest).takeIf { loanRecord.interest },
        loanRecord.convertedAmount?.let {
            "${it.format(record.loanCurrencyCode)} ${record.loanCurrencyCode}"
        },
        account?.name
    ).joinToString(" · ")

    RecordRow(
        modifier = modifier,
        index = index,
        count = count,
        title = title,
        details = details,
        // A lender gets money back when the loan shrinks, a borrower gets it when it grows.
        isIncome = (loan.type == LoanType.BORROW) == increases,
        amount = loanRecord.amount,
        currency = record.loanRecordCurrencyCode.takeIf { it != currency },
        formatCurrency = record.loanRecordCurrencyCode,
        onClick = onClick,
        onLongClick = account?.let { { onAccountClick(it) } }
    )
}

@Composable
private fun InitialRecordRow(
    index: Int,
    count: Int,
    loan: Loan,
    currency: String,
    onClick: () -> Unit
) {
    val note = loan.note?.takeIf { it.isNotBlank() }
    val initial = stringResource(R.string.initial_loan_record)

    RecordRow(
        index = index,
        count = count,
        title = note ?: initial,
        details = if (note != null) initial else "",
        isIncome = loan.type == LoanType.BORROW,
        amount = loan.amount,
        currency = null,
        formatCurrency = currency,
        onClick = onClick
    )
}

@Composable
private fun RecordRow(
    index: Int,
    count: Int,
    title: String,
    details: String,
    isIncome: Boolean,
    amount: Double,
    /** Null when it is the currency of the loan, which the header shows. */
    currency: String?,
    formatCurrency: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val number = (if (isIncome) "+" else Minus) + amount.format(formatCurrency)

    GroupedListItem(
        modifier = modifier.testTag("loan_record_item"),
        index = index,
        count = count,
        onClick = onClick,
        onLongClick = onLongClick,
        leading = {
            IconCircle(icon = if (isIncome) R.drawable.ic_income else R.drawable.ic_expense)
        },
        supporting = details.takeIf { it.isNotEmpty() }?.let {
            { Text(text = it, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    ) {
        TitleAndAmount(
            title = title,
            amount = listOfNotNull(number, currency).joinToString(" "),
            amountModifier = Modifier.testTag("amount_currency_b1"),
            amountColor = if (isIncome) colors.income else colors.onSurface
        )
    }
}

private fun percentOf(part: Double, total: Double): Double =
    if (total != 0.0) part / total else 0.0

/** For Preview purpose **/
private val testDateTime = LocalDateTime.of(2023, 4, 27, 0, 35)

private fun previewRecord(
    amount: Double,
    daysAgo: Long,
    note: String? = null,
    type: LoanRecordType = LoanRecordType.DECREASE,
) = DisplayLoanRecord(
    LoanRecord(
        amount = amount,
        dateTime = testDateTime.minusDays(daysAgo).toInstant(ZoneOffset.UTC),
        note = note,
        loanId = UUID.randomUUID(),
        loanRecordType = type
    ),
    loanRecordCurrencyCode = "IDR"
)

@Preview
@Composable
private fun Preview_Records(theme: Theme = Theme.LIGHT) {
    IvyWalletPreview(theme) {
        UI(
            LoanDetailsScreenState(
                baseCurrency = "IDR",
                loan = Loan(
                    name = "Andi",
                    amount = 5_000_000.0,
                    color = MaterialTheme.colorScheme.error.toArgb(),
                    type = LoanType.LEND,
                    dateTime = testDateTime.minusMonths(1),
                ),
                displayLoanRecords = persistentListOf(
                    previewRecord(750_000.0, 0, "Cicilan kedua lewat transfer bank"),
                    previewRecord(500_000.0, 3, type = LoanRecordType.INCREASE),
                    previewRecord(1_250_000.0, 3),
                ),
                loanTotalAmount = 5_500_000.0,
                amountPaid = 2_000_000.0,
                loanAmountPaid = 0.0,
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
