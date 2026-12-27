package com.ivy.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import com.ivy.base.model.TransactionType
import com.ivy.navigation.EditPlannedScreen
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.Navigation
import com.ivy.navigation.TemplatesScreen
import java.util.UUID

@Immutable
class AddActions(
    val expense: () -> Unit,
    val income: () -> Unit,
    val transfer: () -> Unit,
    val plannedPayment: () -> Unit,
    /** Null while there is no template. */
    val fromTemplate: (() -> Unit)?,
)

/** What the add menu opens. A new transaction starts in the account or the category of the screen. */
@Composable
fun rememberAddActions(
    navigation: Navigation,
    accountId: UUID? = null,
    categoryId: UUID? = null,
    hasTemplates: Boolean = false,
): AddActions = remember(navigation, accountId, categoryId, hasTemplates) {
    fun add(type: TransactionType, category: UUID? = categoryId) = {
        navigation.navigateTo(
            EditTransactionScreen(
                initialTransactionId = null,
                type = type,
                accountId = accountId,
                categoryId = category
            )
        )
    }
    AddActions(
        expense = add(TransactionType.EXPENSE),
        income = add(TransactionType.INCOME),
        // A transfer has no category
        transfer = add(TransactionType.TRANSFER, category = null),
        plannedPayment = {
            navigation.navigateTo(
                EditPlannedScreen(
                    type = TransactionType.EXPENSE,
                    plannedPaymentRuleId = null,
                    accountId = accountId,
                    categoryId = categoryId
                )
            )
        },
        fromTemplate = if (hasTemplates) {
            { navigation.navigateTo(TemplatesScreen) }
        } else {
            null
        }
    )
}
