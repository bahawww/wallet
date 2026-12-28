package com.ivy.budgets

import java.util.UUID

sealed interface BudgetScreenEvent {
    /** The budgets of one group in their new order, without "Semua pengeluaran". */
    data class OnReorder(
        val newOrder: List<UUID>,
        val onFailed: (retry: () -> Unit) -> Unit,
    ) : BudgetScreenEvent
}
