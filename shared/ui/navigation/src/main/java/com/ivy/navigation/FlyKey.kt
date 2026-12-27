package com.ivy.navigation

import com.ivy.base.model.TransactionType

/**
 * The SharedFly key of what [screen] shows big ("Kunci SharedFly" in 02-peta), null when nothing flies
 * to it. A key that ends in "-" stands for every key that starts with it.
 */
internal fun flyKeyOf(screen: Screen): String? = when (screen) {
    AccountsScreen -> "cd-"
    PlannedPaymentsScreen -> "cal"
    is TransactionsScreen -> when {
        screen.accountId != null -> "cd-${screen.accountId}"
        screen.unspecifiedCategory == true -> "kt-none"
        screen.categoryId != null -> "kt-${screen.categoryId}"
        screen.transactionType == TransactionType.TRANSFER -> "kt-transfer"
        else -> null
    }

    is EditTransactionScreen -> screen.initialTransactionId?.let { "tx-$it" }
    is EditPlannedScreen -> screen.plannedPaymentRuleId?.let { "sub-$it" }
    is BudgetDetailsScreen -> "ag-${screen.budgetId}"
    is SavingsGoalDetailsScreen -> "tg-${screen.goalId}"
    is LoanDetailsScreen -> "pj-${screen.loanId}"
    else -> null
}

internal fun matchesFlyKey(wanted: String): (String) -> Boolean =
    { if (wanted.endsWith('-')) it.startsWith(wanted) else it == wanted }
