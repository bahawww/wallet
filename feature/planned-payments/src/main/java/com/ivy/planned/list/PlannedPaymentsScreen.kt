package com.ivy.planned.list

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.ivy.base.legacy.Theme
import com.ivy.base.model.TransactionType
import com.ivy.base.time.TimeProvider
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.IntervalType
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.IconAsset
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.design.api.LocalTimeProvider
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.datamodel.PlannedPaymentRule
import com.ivy.navigation.EditPlannedScreen
import com.ivy.navigation.PlannedPaymentsScreen
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.component.ActionChip
import com.ivy.ui.component.BarIconButton
import com.ivy.ui.component.LoadingState
import com.ivy.ui.component.WalletScaffold
import com.ivy.ui.component.isScrolledPast
import com.ivy.ui.rememberScrollPositionListState
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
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

    val listState = rememberScrollPositionListState(key = "plannedPayments")
    WalletScaffold(
        title = stringResource(R.string.planned_payments_inline),
        onBack = { nav.back() },
        isScrolled = listState.isScrolledPast(),
        actions = {
            // The empty state has its own button
            if (state.hasPayments) AddAction(onClick = addPayment)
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
                listState = listState
            )
        }
    }
}

/** A small screen with large text has no room for the word next to the title. */
@Composable
private fun AddAction(onClick: () -> Unit) {
    if (isNarrowWithLargeText()) {
        BarIconButton(
            icon = R.drawable.ic_add,
            contentDescription = stringResource(R.string.add_payment),
            onClick = onClick
        )
    } else {
        ActionChip(text = stringResource(R.string.add), icon = R.drawable.ic_add, onClick = onClick)
    }
}

@Composable
internal fun isNarrowWithLargeText(): Boolean =
    LocalDensity.current.fontScale > 1f && LocalConfiguration.current.screenWidthDp < NarrowWidthDp

private const val NarrowWidthDp = 400

/** Dates in the screenshots must not depend on the day they are taken. */
private object PreviewClock : TimeProvider {
    private val now = LocalDateTime.of(2026, 12, 24, 12, 0)

    override fun getZoneId(): ZoneId = ZoneOffset.UTC
    override fun utcNow(): Instant = now.toInstant(ZoneOffset.UTC)
    override fun localNow(): LocalDateTime = now
    override fun localDateNow(): LocalDate = now.toLocalDate()
    override fun localTimeNow(): LocalTime = now.toLocalTime()
}

@Preview
@Composable
private fun Preview(theme: Theme = Theme.LIGHT) {
    IvyWalletPreview(theme) {
        val bank = Account(name = "BCA", color = 0, currency = "IDR", icon = "bank")
        val wallet = Account(name = "GoPay", color = 0, currency = "IDR", icon = "revolut")
        fun category(name: String, icon: String) = Category(
            name = NotBlankTrimmedString.unsafe(name),
            color = ColorInt(0),
            icon = IconAsset.unsafe(icon),
            id = CategoryId(UUID.randomUUID()),
            orderNum = 0.0,
        )
        val bills = category("Bills", "bills")
        val leisure = category("Entertainment", "game")
        fun rule(
            title: String,
            amount: Double,
            interval: IntervalType?,
            category: Category? = bills,
            account: Account = bank,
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
        val phone = rule("Telkomsel", 115_000.0, IntervalType.MONTH, account = wallet)
        val internet = rule("IndiHome", 385_000.0, IntervalType.MONTH)
        val salary = rule(
            "Gaji",
            10_000_000.0,
            IntervalType.MONTH,
            category = null,
            type = TransactionType.INCOME
        )
        val streaming = rule("Netflix", 186_000.0, IntervalType.MONTH, category = leisure)
        val tax = rule("Pajak motor", 250_000.0, null)

        CompositionLocalProvider(LocalTimeProvider provides PreviewClock) {
            UI(
                PlannedPaymentsScreenState(
                    isLoading = false,
                    currency = "IDR",
                    accounts = persistentListOf(bank, wallet),
                    categories = persistentListOf(bills, leisure),
                    oneTimePlannedPayment = persistentListOf(tax),
                    oneTimeExpenses = 250_000.0,
                    oneTimeIncome = 0.0,
                    recurringPlannedPayment = persistentListOf(streaming, phone, internet, salary),
                    recurringExpenses = 686_000.0,
                    recurringIncome = 10_000_000.0,
                    isOneTimePaymentsExpanded = true,
                    isRecurringPaymentsExpanded = true,
                    nextDueDates = persistentMapOf(
                        streaming.id to Instant.parse("2026-12-05T09:00:00Z"),
                        phone.id to Instant.parse("2026-12-28T09:00:00Z"),
                        internet.id to Instant.parse("2026-12-30T09:00:00Z"),
                        salary.id to Instant.parse("2026-12-31T09:00:00Z"),
                        tax.id to Instant.parse("2027-03-10T09:00:00Z"),
                    )
                )
            )
        }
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
