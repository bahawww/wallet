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

/**
 * Whether a SharedFly object with [key] may fly when the deeper screen's key is [deeperFlyKey].
 * Row keys ("tx-" and "sub-") only fly when the deeper screen is the detail of that exact item.
 * Other keys ("cd-", "hd-", "cal", "kt-", "ag-", "tg-", "pj-") stay allowed as before.
 */
internal fun isFlyKeyAllowed(key: String, deeperFlyKey: String?): Boolean =
    if (key.startsWith("tx-") || key.startsWith("sub-")) {
        key == deeperFlyKey
    } else {
        true
    }

/** The fly key of the deeper screen in the active transition, falling back to [change] before seek starts. */
internal fun activeFlyKey(
    current: ScreenEntry?,
    target: ScreenEntry?,
    change: ScreenChange,
): String? = when {
    current != null && target != null && current !== target ->
        flyKeyOf(if (current.depth > target.depth) current.screen else target.screen)
    change.from != null && change.to != null && change.from !== change.to ->
        flyKeyOf(if (change.from.depth > change.to.depth) change.from.screen else change.to.screen)
    else -> null
}
