package com.ivy.legacy.ui.component.transaction

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.base.legacy.Transaction
import com.ivy.base.model.TransactionType
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.IconAsset
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.design.api.LocalTimeConverter
import com.ivy.design.api.LocalTimeFormatter
import com.ivy.design.api.LocalTimeProvider
import com.ivy.design.l0_system.Blue
import com.ivy.design.l0_system.Green
import com.ivy.design.l0_system.GreenDark
import com.ivy.design.l0_system.IvyDark
import com.ivy.design.l0_system.Orange
import com.ivy.design.system.FitAmountText
import com.ivy.design.system.HiddenAmount
import com.ivy.design.system.LocalAmountsHidden
import com.ivy.design.system.income
import com.ivy.design.system.rowAmount
import com.ivy.design.system.rowDetail
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.data.AppBaseData
import com.ivy.legacy.data.model.Month
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.ui.component.CategoryIcon
import com.ivy.legacy.utils.format
import com.ivy.legacy.utils.isNotNullOrBlank
import com.ivy.legacy.utils.timeNowUTC
import com.ivy.ui.R
import com.ivy.ui.component.GroupedListItem
import com.ivy.ui.component.IconCircle
import com.ivy.ui.component.QuickChip
import com.ivy.ui.time.TimeFormatter
import java.time.ZoneOffset
import java.util.UUID
import kotlinx.collections.immutable.persistentListOf

/**
 * A row of the card of a day. [index] and [count] are its place in it. In the list of one account
 * ([forAccount]) the account needs no name, and a transfer adds or takes. [showDetails] is for a
 * search, where the description and the tags say why the transaction was found.
 */
@Composable
fun TransactionCard(
    baseData: AppBaseData,
    transaction: Transaction,
    shouldShowAccountSpecificColorInTransactions: Boolean,
    onPayOrGet: (Transaction) -> Unit,
    modifier: Modifier = Modifier,
    index: Int = 0,
    count: Int = 1,
    forAccount: UUID? = null,
    showDetails: Boolean = false,
    onSkipTransaction: (Transaction) -> Unit = {},
    onClick: (Transaction) -> Unit,
) {
    val account = account(transaction.accountId, baseData.accounts)
    val toAccount = account(transaction.toAccountId, baseData.accounts)
    val category = category(transaction.categoryId, baseData.categories)
    val isTransfer = transaction.type == TransactionType.TRANSFER
    val deleted = stringResource(R.string.deleted)
    val title = transaction.title?.takeIf { it.isNotBlank() }
    val detail = when {
        // In the list of one account the title mostly says the other one
        isTransfer && forAccount != null && title != null -> stringResource(R.string.transfer)
        isTransfer -> "${account?.name ?: deleted} \u2192 ${toAccount?.name ?: deleted}"
        // Without a title the category is already the headline
        else -> category?.name?.value.takeIf { title != null }
    }

    GroupedListItem(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("transaction_card"),
        index = index,
        count = count,
        onClick = {
            if (account != null) {
                onClick(transaction)
            }
        },
        leading = { TransactionIcon(transaction.type, category) },
        trailing = {
            Column(horizontalAlignment = Alignment.End) {
                TransactionAmount(
                    transaction = transaction,
                    account = account,
                    toAccount = toAccount,
                    baseCurrency = baseData.baseCurrency,
                    forAccount = forAccount
                )
                if (!isTransfer && forAccount == null) {
                    AccountName(
                        name = account?.name ?: deleted,
                        color = account?.color?.let(::Color)
                            ?.takeIf { shouldShowAccountSpecificColorInTransactions }
                    )
                }
            }
        },
        supporting = {
            Column {
                detail?.let {
                    Text(text = it, maxLines = if (isTransfer) 2 else 1, overflow = TextOverflow.Ellipsis)
                }
                if (showDetails) TransactionDetails(transaction)
                if (transaction.dueDate != null && transaction.dateTime == null) {
                    DueDate(transaction)
                    DueActions(
                        type = transaction.type,
                        onSkip = { onSkipTransaction(transaction) },
                        onPayOrGet = { onPayOrGet(transaction) }
                    )
                }
            }
        }
    ) {
        Text(
            text = title ?: category?.name?.value ?: stringResource(transaction.type.label()),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** The icon of the category, or the direction of the money when there is none. */
@Composable
fun TransactionIcon(type: TransactionType, category: Category?) {
    when {
        type == TransactionType.TRANSFER -> IconCircle(R.drawable.ic_custom_transfer)
        category != null -> CategoryIcon(iconName = category.icon?.id)
        type == TransactionType.INCOME -> IconCircle(R.drawable.ic_income)
        else -> IconCircle(R.drawable.ic_expense)
    }
}

@Composable
private fun TransactionAmount(
    transaction: Transaction,
    account: Account?,
    toAccount: Account?,
    baseCurrency: String,
    forAccount: UUID?,
) {
    val colors = MaterialTheme.colorScheme
    val currency = account?.currency ?: baseCurrency
    val toCurrency = toAccount?.currency ?: baseCurrency
    val sent = amountIn(transaction.amount.toDouble(), currency, baseCurrency)
    val received = amountIn(transaction.toAmount.toDouble(), toCurrency, baseCurrency)
    val style = MaterialTheme.typography.rowAmount

    if (LocalAmountsHidden.current) {
        Text(text = HiddenAmount, style = style)
        return
    }

    val isTransfer = transaction.type == TransactionType.TRANSFER
    val adds = if (isTransfer) {
        forAccount == transaction.toAccountId
    } else {
        transaction.type == TransactionType.INCOME
    }
    // Between two accounts the total does not change
    val isNeutral = isTransfer && forAccount == null
    FitAmountText(
        modifier = Modifier.testTag("amount_currency_b1"),
        text = when {
            isNeutral -> sent
            isTransfer && adds -> "+$received"
            adds -> "+$sent"
            else -> "$Minus$sent"
        },
        style = if (isNeutral) style.copy(fontWeight = FontWeight.Medium) else style,
        color = when {
            isNeutral -> colors.onSurfaceVariant
            adds -> colors.income
            else -> colors.onSurface
        }
    )
    if (isNeutral && toCurrency != currency) {
        FitAmountText(
            text = received,
            style = MaterialTheme.typography.rowDetail,
            color = colors.onSurfaceVariant
        )
    }
}

/** Only an amount in another currency than the totals needs to say which one it is. */
private fun amountIn(amount: Double, currency: String, baseCurrency: String): String =
    amount.format(currency) + if (currency == baseCurrency) "" else " $currency"

@Composable
private fun AccountName(name: String, color: Color?) {
    Text(
        modifier = Modifier.widthIn(max = 120.dp),
        text = name,
        style = MaterialTheme.typography.rowDetail,
        color = color ?: MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun TransactionDetails(transaction: Transaction) {
    val description = getTransactionDescription(transaction)
    if (!description.isNullOrBlank()) {
        Text(text = description, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
    if (transaction.tags.isNotEmpty()) {
        Text(text = transaction.tags.joinToString(separator = "  ") { "#${it.name}" })
    }
}

@Composable
private fun DueDate(transaction: Transaction) {
    val due = transaction.dueDate ?: return
    val dueDay = with(LocalTimeConverter.current) { due.toLocalDate() }
    val formattedDate = with(LocalTimeFormatter.current) {
        due.formatLocal(TimeFormatter.Style.DateOnly(includeWeekDay = true))
    }
    Text(
        text = stringResource(R.string.due_on, formattedDate),
        // Late from the day after, like in the lists
        color = if (dueDay.isBefore(LocalTimeProvider.current.localDateNow())) {
            MaterialTheme.colorScheme.error
        } else {
            LocalContentColor.current
        }
    )
}

@Composable
private fun DueActions(
    type: TransactionType,
    onSkip: () -> Unit,
    onPayOrGet: () -> Unit,
) {
    Row(
        modifier = Modifier.padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        DueAction(if (type == TransactionType.EXPENSE) R.string.pay else R.string.get, onPayOrGet)
        DueAction(R.string.skip, onSkip)
    }
}

@Composable
private fun DueAction(@StringRes text: Int, onClick: () -> Unit) {
    QuickChip(text = stringResource(text), onClick = onClick)
}

@Composable
private fun getTransactionDescription(transaction: Transaction): String? {
    val paidFor = with(LocalTimeConverter.current) {
        transaction.paidFor?.toLocalDateTime()
    }
    return when {
        transaction.description.isNotNullOrBlank() -> transaction.description!!
        transaction.recurringRuleId != null &&
                transaction.dueDate == null &&
                paidFor != null -> {
            stringResource(
                R.string.bill_paid,
                Month.fromMonthValue(paidFor.monthValue).name,
                paidFor.year.toString()
            )
        }

        else -> null
    }
}

@StringRes
fun TransactionType.label(): Int = when (this) {
    TransactionType.INCOME -> R.string.income
    TransactionType.EXPENSE -> R.string.expense
    TransactionType.TRANSFER -> R.string.transfer
}

/** As wide as a plus, unlike a hyphen. */
const val Minus = "\u2212"

@Preview
@Composable
private fun PreviewUpcomingExpense() {
    IvyWalletPreview {
        LazyColumn(Modifier.fillMaxSize()) {
            val cash = Account(name = "Cash", Green.toArgb())
            val food = Category(
                name = NotBlankTrimmedString.unsafe("Food"),
                color = ColorInt(Blue.toArgb()),
                icon = null,
                id = CategoryId(UUID.randomUUID()),
                orderNum = 0.0,
            )

            item {
                TransactionCard(
                    baseData = AppBaseData(
                        baseCurrency = "BGN",
                        categories = persistentListOf(food),
                        accounts = persistentListOf(cash)
                    ),
                    transaction = Transaction(
                        accountId = cash.id,
                        title = "Lidl pazar",
                        categoryId = food.id.value,
                        amount = 250.75.toBigDecimal(),
                        dueDate = timeNowUTC().plusDays(5).toInstant(ZoneOffset.UTC),
                        dateTime = null,
                        type = TransactionType.EXPENSE,
                    ),
                    shouldShowAccountSpecificColorInTransactions = false,
                    onPayOrGet = {},
                ) {
                }
            }
        }
    }
}

@Preview
@Composable
private fun PreviewUpcomingExpenseBadgeSecondRow() {
    IvyWalletPreview {
        LazyColumn(Modifier.fillMaxSize()) {
            val cash = Account(name = "Cash", Green.toArgb())
            val food = Category(
                name = NotBlankTrimmedString.unsafe("Food-Travel-Entertaiment-Food"),
                color = ColorInt(Blue.toArgb()),
                icon = null,
                id = CategoryId(UUID.randomUUID()),
                orderNum = 0.0,
            )

            item {
                TransactionCard(
                    baseData = AppBaseData(
                        baseCurrency = "BGN",
                        categories = persistentListOf(food),
                        accounts = persistentListOf(cash)
                    ),
                    transaction = Transaction(
                        accountId = cash.id,
                        title = "Lidl pazar",
                        categoryId = food.id.value,
                        amount = 250.75.toBigDecimal(),
                        dueDate = timeNowUTC().plusDays(5).toInstant(ZoneOffset.UTC),
                        dateTime = null,
                        type = TransactionType.EXPENSE,
                    ),
                    shouldShowAccountSpecificColorInTransactions = false,
                    onPayOrGet = {},
                ) {
                }
            }
        }
    }
}

@Preview
@Composable
private fun PreviewOverdueExpense() {
    IvyWalletPreview {
        LazyColumn(Modifier.fillMaxSize()) {
            val cash = Account(name = "Cash", color = Green.toArgb())
            val food = Category(
                name = NotBlankTrimmedString.unsafe("Rent"),
                color = ColorInt(Green.toArgb()),
                icon = null,
                id = CategoryId(UUID.randomUUID()),
                orderNum = 0.0,
            )

            item {
                TransactionCard(
                    baseData = AppBaseData(
                        baseCurrency = "BGN",
                        categories = persistentListOf(food),
                        accounts = persistentListOf(cash)
                    ),
                    transaction = Transaction(
                        accountId = cash.id,
                        title = "Rent",
                        categoryId = food.id.value,
                        amount = 500.0.toBigDecimal(),
                        dueDate = timeNowUTC().minusDays(5).toInstant(ZoneOffset.UTC),
                        dateTime = null,
                        type = TransactionType.EXPENSE
                    ),
                    shouldShowAccountSpecificColorInTransactions = false,
                    onPayOrGet = {},
                ) {
                }
            }
        }
    }
}

@Preview
@Composable
private fun PreviewNormalExpense() {
    IvyWalletPreview {
        LazyColumn(Modifier.fillMaxSize()) {
            val cash = Account(name = "Cash", color = Green.toArgb())
            val food = Category(
                name = NotBlankTrimmedString.unsafe("Bitovi"),
                color = ColorInt(Orange.toArgb()),
                icon = IconAsset.unsafe("groceries"),
                id = CategoryId(UUID.randomUUID()),
                orderNum = 0.0,
            )

            item {
                TransactionCard(
                    baseData = AppBaseData(
                        baseCurrency = "BGN",
                        categories = persistentListOf(food),
                        accounts = persistentListOf(cash)
                    ),
                    transaction = Transaction(
                        accountId = cash.id,
                        title = "Близкия магазин",
                        categoryId = food.id.value,
                        amount = 32.51.toBigDecimal(),
                        dateTime = timeNowUTC().toInstant(ZoneOffset.UTC),
                        type = TransactionType.EXPENSE
                    ),
                    shouldShowAccountSpecificColorInTransactions = false,
                    onPayOrGet = {},
                ) {
                }
            }
        }
    }
}

@Preview
@Composable
private fun PreviewIncome() {
    IvyWalletPreview {
        LazyColumn(Modifier.fillMaxSize()) {
            val cash = Account(name = "DSK Bank", color = Green.toArgb())
            val category = Category(
                name = NotBlankTrimmedString.unsafe("Salary"),
                color = ColorInt(GreenDark.toArgb()),
                icon = null,
                id = CategoryId(UUID.randomUUID()),
                orderNum = 0.0,
            )

            item {
                TransactionCard(
                    baseData = AppBaseData(
                        baseCurrency = "BGN",
                        categories = persistentListOf(category),
                        accounts = persistentListOf(cash)
                    ),
                    transaction = Transaction(
                        accountId = cash.id,
                        title = "Qredo Salary May",
                        categoryId = category.id.value,
                        amount = 8049.70.toBigDecimal(),
                        dateTime = timeNowUTC().toInstant(ZoneOffset.UTC),
                        type = TransactionType.INCOME
                    ),
                    shouldShowAccountSpecificColorInTransactions = false,
                    onPayOrGet = {},
                ) {
                }
            }
        }
    }
}

@Preview
@Composable
private fun PreviewTransfer() {
    IvyWalletPreview {
        LazyColumn(Modifier.fillMaxSize()) {
            val acc1 = Account(name = "DSK Bank", color = Green.toArgb(), icon = "bank")
            val acc2 = Account(name = "Revolut", color = IvyDark.toArgb(), icon = "revolut")

            item {
                TransactionCard(
                    baseData = AppBaseData(
                        baseCurrency = "BGN",
                        categories = persistentListOf(),
                        accounts = persistentListOf(acc1, acc2)
                    ),
                    transaction = Transaction(
                        accountId = acc1.id,
                        toAccountId = acc2.id,
                        title = "Top-up revolut",
                        amount = 1000.0.toBigDecimal(),
                        dateTime = timeNowUTC().toInstant(ZoneOffset.UTC),
                        type = TransactionType.TRANSFER
                    ),
                    shouldShowAccountSpecificColorInTransactions = false,
                    onPayOrGet = {},
                ) {
                }
            }
        }
    }
}

@Preview
@Composable
private fun PreviewTransfer_differentCurrency() {
    IvyWalletPreview {
        LazyColumn(Modifier.fillMaxSize()) {
            val acc1 = Account(name = "DSK Bank", color = Green.toArgb(), icon = "bank")
            val acc2 = Account(
                name = "Revolut",
                currency = "EUR",
                color = IvyDark.toArgb(),
                icon = "revolut"
            )

            item {
                TransactionCard(
                    baseData = AppBaseData(
                        baseCurrency = "BGN",
                        categories = persistentListOf(),
                        accounts = persistentListOf(acc1, acc2)
                    ),
                    transaction = Transaction(
                        accountId = acc1.id,
                        toAccountId = acc2.id,
                        title = "Top-up revolut",
                        amount = 1000.0.toBigDecimal(),
                        toAmount = 510.toBigDecimal(),
                        dateTime = timeNowUTC().toInstant(ZoneOffset.UTC),
                        type = TransactionType.TRANSFER
                    ),
                    shouldShowAccountSpecificColorInTransactions = true,
                    onPayOrGet = {},
                ) {
                }
            }
        }
    }
}
