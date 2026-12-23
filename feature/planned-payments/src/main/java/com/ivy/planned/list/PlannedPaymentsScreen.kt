package com.ivy.planned.list

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.ivy.base.legacy.Theme
import com.ivy.base.model.TransactionType
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.IntervalType
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.IconAsset
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.datamodel.PlannedPaymentRule
import com.ivy.navigation.EditPlannedScreen
import com.ivy.navigation.PlannedPaymentsScreen
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.component.LoadingState
import com.ivy.ui.component.WalletScaffold
import com.ivy.ui.rememberScrollPositionListState
import java.time.Instant
import java.util.UUID
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf

@Composable
fun PlannedPaymentsScreen(screen: PlannedPaymentsScreen) {
    val viewModel: PlannedPaymentsViewModel = screenScopedViewModel()
    val uiState = viewModel.uiState()

    UI(
        state = uiState,
        onEvent = viewModel::onEvent
    )
}

@Composable
private fun UI(
    state: PlannedPaymentsScreenState,
    onEvent: (PlannedPaymentsScreenEvent) -> Unit = {}
) {
    val nav = navigation()
    val addPayment = {
        nav.navigateTo(
            EditPlannedScreen(
                type = TransactionType.EXPENSE,
                plannedPaymentRuleId = null
            )
        )
    }

    WalletScaffold(
        title = stringResource(R.string.planned_payments_inline),
        onBack = { nav.back() },
        floatingActionButton = {
            // The empty state has its own button
            if (state.hasPayments) {
                ExtendedFloatingActionButton(
                    onClick = addPayment,
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.add_payment)
                        )
                    },
                    text = { Text(text = stringResource(R.string.add_payment)) }
                )
            }
        }
    ) { innerPadding ->
        if (state.isLoading) {
            LoadingState(Modifier.padding(innerPadding))
        } else {
            PlannedPaymentsLazyColumn(
                innerPadding = innerPadding,
                state = state,
                onEvent = onEvent,
                onAdd = addPayment,
                listState = rememberScrollPositionListState(key = "plannedPayments")
            )
        }
    }
}

@Preview
@Composable
private fun Preview(theme: Theme = Theme.LIGHT) {
    IvyWalletPreview(theme) {
        val account = Account(
            name = "Cash",
            color = MaterialTheme.colorScheme.tertiary.toArgb(),
            currency = "IDR"
        )
        fun category(name: String, color: Color, icon: String) = Category(
            name = NotBlankTrimmedString.unsafe(name),
            color = ColorInt(color.toArgb()),
            icon = IconAsset.unsafe(icon),
            id = CategoryId(UUID.randomUUID()),
            orderNum = 0.0,
        )
        val home = category("Home", MaterialTheme.colorScheme.tertiary, "house")
        val leisure = category("Entertainment", MaterialTheme.colorScheme.secondary, "music")
        fun rule(
            title: String,
            category: Category?,
            amount: Double,
            interval: IntervalType?,
            type: TransactionType = TransactionType.EXPENSE
        ) = PlannedPaymentRule(
            accountId = account.id,
            title = title,
            categoryId = category?.id?.value,
            amount = amount,
            startDate = Instant.parse("2023-01-05T09:00:00Z"),
            oneTime = interval == null,
            intervalType = interval,
            intervalN = interval?.let { 1 },
            type = type
        )
        val tax = rule("Property tax", home, 1_750_000.0, null)
        val rent = rule("Rent", home, 3_500_000.0, IntervalType.MONTH)
        val salary = rule("Salary", null, 8_000_000.0, IntervalType.MONTH, TransactionType.INCOME)
        val music = rule("Music subscription for the family", leisure, 600_000.0, IntervalType.YEAR)

        UI(
            PlannedPaymentsScreenState(
                isLoading = false,
                currency = "IDR",
                accounts = persistentListOf(account),
                categories = persistentListOf(home, leisure),
                oneTimePlannedPayment = persistentListOf(tax),
                oneTimeExpenses = 1_750_000.0,
                oneTimeIncome = 0.0,
                recurringPlannedPayment = persistentListOf(rent, salary, music),
                recurringExpenses = 3_550_000.0,
                recurringIncome = 8_000_000.0,
                isOneTimePaymentsExpanded = true,
                isRecurringPaymentsExpanded = true,
                nextDueDates = persistentMapOf(
                    tax.id to Instant.parse("2090-03-10T09:00:00Z"),
                    rent.id to Instant.parse("2023-01-05T09:00:00Z"),
                    salary.id to Instant.parse("2090-01-25T09:00:00Z"),
                    music.id to Instant.parse("2090-06-01T09:00:00Z"),
                )
            )
        )
    }
}

@Preview
@Composable
private fun PreviewEmpty(theme: Theme = Theme.LIGHT) {
    IvyWalletPreview(theme) {
        UI(
            PlannedPaymentsScreenState(
                isLoading = false,
                currency = "IDR",
                accounts = persistentListOf(),
                categories = persistentListOf(),
                oneTimePlannedPayment = persistentListOf(),
                oneTimeExpenses = 0.0,
                oneTimeIncome = 0.0,
                recurringPlannedPayment = persistentListOf(),
                recurringExpenses = 0.0,
                recurringIncome = 0.0,
                isOneTimePaymentsExpanded = true,
                isRecurringPaymentsExpanded = true,
                nextDueDates = persistentMapOf()
            )
        )
    }
}

/** For screenshot testing */
@Composable
fun PlannedPaymentsUiTest(isDark: Boolean) {
    Preview(if (isDark) Theme.DARK else Theme.LIGHT)
}

/** For screenshot testing */
@Composable
fun PlannedPaymentsEmptyUiTest(isDark: Boolean) {
    PreviewEmpty(if (isDark) Theme.DARK else Theme.LIGHT)
}
