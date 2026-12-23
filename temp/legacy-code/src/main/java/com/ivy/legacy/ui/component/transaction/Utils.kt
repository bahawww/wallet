package com.ivy.legacy.ui.component.transaction

import androidx.compose.runtime.Composable
import com.ivy.data.model.Category
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.ivyWalletCtx
import java.util.UUID

@Deprecated("Old design system. Use `:ivy-design` and Material3")
@Composable
fun category(
    categoryId: UUID?,
    categories: List<Category>
): Category? {
    val targetId = categoryId ?: return null
    // The cache only refreshes on Home, so it can be older than the list from the screen
    return categories.find { it.id.value == targetId } ?: ivyWalletCtx().categoryMap[targetId]
}

@Deprecated("Old design system. Use `:ivy-design` and Material3")
@Composable
fun account(
    accountId: UUID?,
    accounts: List<Account>
): Account? {
    val targetId = accountId ?: return null
    // The cache only refreshes on Home, so it can be older than the list from the screen
    return accounts.find { it.id == targetId } ?: ivyWalletCtx().accountMap[targetId]
}
