@file:Suppress("DataClassDefaultValues", "DataClassTypedIDs")

package com.ivy.navigation

import com.ivy.base.legacy.Transaction
import com.ivy.base.model.TransactionType
import com.ivy.data.model.IntervalType
import com.ivy.data.model.LoanType
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

data object MainScreen : Screen {
    override val isLegacy: Boolean
        get() = true
    override val pane: PaneRole
        get() = PaneRole.List
}

data class OnboardingScreen(
    val start: IntroStart = IntroStart.First
) : Screen {
    override val isLegacy: Boolean
        get() = true
    override val pane: PaneRole
        get() = PaneRole.Full
}

data class EditTransactionScreen(
    val initialTransactionId: UUID?,
    val type: TransactionType,
    // extras
    val accountId: UUID? = null,
    val categoryId: UUID? = null,
    val toAccountId: UUID? = null,
    val amount: Double? = null,
    /** What it says is filled in, without a link to it. */
    val templateId: UUID? = null,
    /** The transaction that is filled in again, without a link to it. */
    val copyOf: UUID? = null,
) : Screen {
    override val isLegacy: Boolean
        get() = true
    override val rises: Boolean
        get() = initialTransactionId == null
    override val pane: PaneRole
        get() = if (initialTransactionId == null) PaneRole.Dialog else PaneRole.Detail
}

data class TransactionsScreen(
    val accountId: UUID? = null,
    val categoryId: UUID? = null,
    val unspecifiedCategory: Boolean? = false,
    val transactionType: TransactionType? = null,
    val accountIdFilterList: List<UUID> = persistentListOf(),
    val transactions: List<Transaction> = persistentListOf()
) : Screen {
    override val isLegacy: Boolean
        get() = true
}

/**
 * Whether what the user adds here is in the list afterwards. It is not when another screen picked the
 * transactions, and a category that only stands for the ones without a category can't be chosen.
 */
val TransactionsScreen.canAdd: Boolean
    get() = accountId != null ||
        (categoryId != null && unspecifiedCategory != true && transactions.isEmpty())

data class PieChartStatisticScreen(
    val type: TransactionType,
    val filterExcluded: Boolean = true,
    val accountList: ImmutableList<UUID> = persistentListOf(),
    val transactions: ImmutableList<Transaction> = persistentListOf(),
    val treatTransfersAsIncomeExpense: Boolean = false
) : Screen {
    override val isLegacy: Boolean
        get() = true
}

data class EditPlannedScreen(
    val plannedPaymentRuleId: UUID?,
    val type: TransactionType,
    val amount: Double? = null,
    val accountId: UUID? = null,
    val categoryId: UUID? = null,
    val title: String? = null,
    val description: String? = null,
    val intervalN: Int? = null,
    val intervalType: IntervalType? = null,
    val oneTime: Boolean? = null,
    val startDate: LocalDate? = null,
    val tagIds: List<UUID> = persistentListOf(),
    val fromEntry: Boolean = false,
) : Screen {
    override val isLegacy: Boolean
        get() = true
    override val rises: Boolean
        get() = plannedPaymentRuleId == null
    override val pane: PaneRole
        get() = if (plannedPaymentRuleId == null) PaneRole.Dialog else PaneRole.Detail

    fun mandatoryFilled(): Boolean {
        return amount != null && amount > 0.0 &&
                accountId != null
    }
}

data object AccountsScreen : Screen {
    override val isLegacy: Boolean
        get() = true
    override val pane: PaneRole
        get() = PaneRole.List
}

data object PlannedPaymentsScreen : Screen {
    override val isLegacy: Boolean
        get() = true
    override val pane: PaneRole
        get() = PaneRole.List
}

data object CategoriesScreen : Screen {
    override val isLegacy: Boolean
        get() = true
    override val pane: PaneRole
        get() = PaneRole.List
}

data object SettingsScreen : Screen {
    override val isLegacy: Boolean
        get() = true
    override val pane: PaneRole
        get() = PaneRole.List
}

data class ImportScreen(
    val launchedFromOnboarding: Boolean,
    val restoreBackup: Boolean = false,
) : Screen {
    override val isLegacy: Boolean
        get() = true
}

data object BudgetScreen : Screen {
    override val isLegacy: Boolean
        get() = true
    override val pane: PaneRole
        get() = PaneRole.List
}

data object SavingsGoalsScreen : Screen {
    override val isLegacy: Boolean
        get() = true
    override val pane: PaneRole
        get() = PaneRole.List
}

data object LoansScreen : Screen {
    override val isLegacy: Boolean
        get() = true
    override val pane: PaneRole
        get() = PaneRole.List
}

data object SearchScreen : Screen {
    override val isLegacy: Boolean
        get() = true
    override val pane: PaneRole
        get() = PaneRole.List
}

data class LoanDetailsScreen(
    val loanId: UUID,
    /** For the title while the loan loads. */
    val type: LoanType? = null,
) : Screen {
    override val isLegacy: Boolean
        get() = true
}

data object ExchangeRatesScreen : Screen {
    override val isLegacy: Boolean
        get() = true
}

data object TemplatesScreen : Screen

data object FeaturesScreen : Screen

data object AttributionsScreen : Screen

data class DisclaimerScreen(
    val next: AfterAgree = AfterAgree.Existing
) : Screen {
    override val pane: PaneRole
        get() = PaneRole.Full
}

data class EditAccountScreen(
    val accountId: UUID?,
) : Screen {
    override val rises: Boolean
        get() = true
    override val pane: PaneRole
        get() = PaneRole.Dialog
}

data class BalanceForecastScreen(
    val month: YearMonth? = null,
) : Screen

data class MonthSummaryScreen(
    /** Null is the period that the other pages show. */
    val month: YearMonth? = null,
) : Screen

/** One day, or the days of one point of Tren. Only the right pane of a tablet shows it. */
data class DayScreen(
    val from: LocalDate,
    val to: LocalDate = from,
) : Screen

data object AllSchedulesScreen : Screen {
    override val pane: PaneRole
        get() = PaneRole.List
}

data class BudgetDetailsScreen(
    val budgetId: UUID,
) : Screen

data object NewBudgetScreen : Screen {
    override val rises: Boolean
        get() = true
    override val pane: PaneRole
        get() = PaneRole.Dialog
}

data class SavingsGoalDetailsScreen(
    val goalId: UUID,
) : Screen

data object NewSavingsGoalScreen : Screen {
    override val rises: Boolean
        get() = true
    override val pane: PaneRole
        get() = PaneRole.Dialog
}

data class EditLoanScreen(
    val type: LoanType,
) : Screen {
    override val rises: Boolean
        get() = true
    override val pane: PaneRole
        get() = PaneRole.Dialog
}

data class EditLoanRecordScreen(
    val loanId: UUID,
    val recordId: UUID?,
    val initial: Boolean,
) : Screen {
    override val rises: Boolean
        get() = true
    override val pane: PaneRole
        get() = PaneRole.Dialog
}

data class EditCategoryScreen(
    val categoryId: UUID?,
    val type: TransactionType,
    val name: String?,
) : Screen {
    override val rises: Boolean
        get() = true
    override val pane: PaneRole
        get() = PaneRole.Dialog
}

data class EditTemplateScreen(
    val templateId: UUID?,
    val fromTransactionId: UUID?,
) : Screen {
    override val rises: Boolean
        get() = true
    override val pane: PaneRole
        get() = PaneRole.Dialog
}

data object NotificationsScreen : Screen

data object AutoBackupScreen : Screen

data class AppLockScreen(
    val step: AppLockStep = AppLockStep.Settings,
) : Screen {
    override val pane: PaneRole
        get() = if (step == AppLockStep.Settings) PaneRole.Detail else PaneRole.Full
}

data object AboutScreen : Screen

/** Where the onboarding starts. */
enum class IntroStart { First, Accounts, ViewOnly }

/** What comes after the disclaimer. */
enum class AfterAgree { Existing, Start, Import, Restore, ViewOnly }

enum class AppLockStep { Settings, TurnOff, OldPin, NewPin }
