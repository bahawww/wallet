package com.ivy.legacy.ui.component.transaction

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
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
import com.ivy.design.system.OnUserColor
import com.ivy.design.system.income
import com.ivy.design.system.tabularNumbers
import com.ivy.design.system.userColor
import com.ivy.design.system.warning
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.data.AppBaseData
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.ui.component.CategoryIcon
import com.ivy.legacy.utils.capitalizeLocal
import com.ivy.legacy.utils.format
import com.ivy.legacy.utils.isNotNullOrBlank
import com.ivy.legacy.utils.timeNowUTC
import com.ivy.ui.R
import com.ivy.ui.component.GroupedListItem
import com.ivy.ui.component.IconShapes
import com.ivy.ui.component.ShapedIcon
import com.ivy.ui.component.groupedListItemColors
import com.ivy.ui.motion.containerTransform
import com.ivy.ui.time.TimeFormatter
import java.time.ZoneOffset
import java.util.UUID
import kotlinx.collections.immutable.persistentListOf

/** A row of a connected group. [index] and [count] are its place among the rows around it. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TransactionCard(
    baseData: AppBaseData,
    transaction: Transaction,
    shouldShowAccountSpecificColorInTransactions: Boolean,
    onPayOrGet: (Transaction) -> Unit,
    modifier: Modifier = Modifier,
    index: Int = 0,
    count: Int = 1,
    onSkipTransaction: (Transaction) -> Unit = {},
    containerKey: String? = null,
    onClick: (Transaction) -> Unit,
) {
    val account = account(transaction.accountId, baseData.accounts)
    val toAccount = account(transaction.toAccountId, baseData.accounts)
    val category = category(transaction.categoryId, baseData.categories)
    val isDue = transaction.dueDate != null && transaction.dateTime == null

    GroupedListItem(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .containerTransform(containerKey, ListItemDefaults.segmentedShapes(index, count).shape)
            .testTag("transaction_card"),
        index = index,
        count = count,
        onClick = {
            if (account != null) {
                onClick(transaction)
            }
        },
        colors = groupedListItemColors(),
        leading = { TransactionIcon(transaction.type, category) },
        trailing = {
            TransactionAmount(
                transaction = transaction,
                currency = account?.currency ?: baseData.baseCurrency,
                toCurrency = toAccount?.currency ?: baseData.baseCurrency
            )
        },
        supporting = {
            Column {
                TransactionPlace(
                    // Without a title the category is already the headline
                    category = category.takeUnless { transaction.title.isNullOrBlank() },
                    account = account,
                    toAccount = toAccount,
                    isTransfer = transaction.type == TransactionType.TRANSFER,
                    showAccountColor = shouldShowAccountSpecificColorInTransactions
                )
                TransactionDetails(transaction)
                if (isDue) {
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
            text = transaction.title?.takeIf { it.isNotBlank() }
                ?: category?.name?.value
                ?: stringResource(transaction.type.label()),
            style = MaterialTheme.typography.bodyLargeEmphasized,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** The color and the icon of the category, or the direction of the money when there is none. */
@Composable
fun TransactionIcon(
    type: TransactionType,
    category: Category?,
) {
    val colors = MaterialTheme.colorScheme
    when {
        type == TransactionType.TRANSFER -> ShapedIcon(
            icon = R.drawable.ic_transfer,
            shape = IconShapes.category,
            containerColor = userColor(colors.secondary),
            contentColor = OnUserColor
        )

        category != null -> CategoryIcon(
            iconName = category.icon?.id,
            color = Color(category.color.value)
        )

        type == TransactionType.INCOME -> ShapedIcon(
            icon = R.drawable.ic_income,
            shape = IconShapes.category,
            containerColor = userColor(colors.income),
            contentColor = OnUserColor
        )

        else -> ShapedIcon(
            icon = R.drawable.ic_expense,
            shape = IconShapes.category,
            containerColor = userColor(colors.outline),
            contentColor = OnUserColor
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TransactionAmount(
    transaction: Transaction,
    currency: String,
    toCurrency: String,
) {
    val isIncome = transaction.type == TransactionType.INCOME
    Column(horizontalAlignment = Alignment.End) {
        FitAmountText(
            modifier = Modifier.testTag("amount_currency_b1"),
            text = "${if (isIncome) "+" else ""}${transaction.amount.toDouble().format(currency)} $currency",
            style = MaterialTheme.typography.bodyLargeEmphasized,
            color = if (isIncome) {
                MaterialTheme.colorScheme.income
            } else {
                MaterialTheme.colorScheme.onSurface
            }
        )
        if (transaction.type == TransactionType.TRANSFER && toCurrency != currency) {
            Text(
                text = "${transaction.toAmount.toDouble().format(toCurrency)} $toCurrency",
                style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun TransactionPlace(
    category: Category?,
    account: Account?,
    toAccount: Account?,
    isTransfer: Boolean,
    showAccountColor: Boolean,
) {
    val deleted = stringResource(R.string.deleted)
    val accountName = account?.name ?: deleted
    Text(
        text = when {
            isTransfer -> "$accountName \u2192 ${toAccount?.name ?: deleted}"
            category != null -> "${category.name.value} \u00B7 $accountName"
            else -> accountName
        },
        style = MaterialTheme.typography.bodyMedium,
        color = account?.color?.let(::Color)?.takeIf { showAccountColor }
            ?: MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun TransactionDetails(transaction: Transaction) {
    val description = getTransactionDescription(transaction)
    if (!description.isNullOrBlank()) {
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }

    if (transaction.tags.isNotEmpty()) {
        Text(
            text = transaction.tags.joinToString(separator = "  ") { "#${it.name}" },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
    }

    transaction.dueDate?.let { due ->
        val formattedDate = with(LocalTimeFormatter.current) {
            due.formatLocal(TimeFormatter.Style.DateOnly(includeWeekDay = true))
        }
        Text(
            text = stringResource(R.string.due_on, formattedDate),
            style = MaterialTheme.typography.labelMedium,
            color = if (due.isAfter(LocalTimeProvider.current.utcNow())) {
                MaterialTheme.colorScheme.warning
            } else {
                MaterialTheme.colorScheme.error
            }
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
        FilledTonalButton(onClick = onPayOrGet, shapes = ButtonDefaults.shapes()) {
            Text(stringResource(if (type == TransactionType.EXPENSE) R.string.pay else R.string.get))
        }
        TextButton(onClick = onSkip, shapes = ButtonDefaults.shapes()) {
            Text(stringResource(R.string.skip))
        }
    }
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
                paidFor.month.name.lowercase().capitalizeLocal(),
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
