package com.ivy.reports

import com.ivy.base.model.TransactionType
import com.ivy.data.model.Category
import com.ivy.data.model.TagId
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.datamodel.Account
import java.util.UUID

data class ReportFilter(
    val id: UUID = UUID.randomUUID(),
    val trnTypes: List<TransactionType>,
    val period: TimePeriod?,
    val accounts: List<Account>,
    val categories: List<Category>,
    val currency: String,
    val minAmount: Double?,
    val maxAmount: Double?,
    val includeKeywords: List<String>,
    val excludeKeywords: List<String>,
    val includedTags: List<TagId>,
    val excludedTags: List<TagId>,
    /** What moved between accounts is income of one and an expense of the other */
    val countsTransfers: Boolean = false,
) {
    companion object {
        fun emptyFilter(
            baseCurrency: String
        ) = ReportFilter(
            trnTypes = emptyList(),
            period = null,
            accounts = emptyList(),
            categories = emptyList(),
            currency = baseCurrency,
            includeKeywords = emptyList(),
            excludeKeywords = emptyList(),
            minAmount = null,
            maxAmount = null,
            includedTags = emptyList(),
            excludedTags = emptyList()
        )

        /** Everything in [period]. The user narrows it down from here. */
        fun everything(
            baseCurrency: String,
            period: TimePeriod,
            accounts: List<Account>,
            categories: List<Category>
        ) = emptyFilter(baseCurrency).copy(
            trnTypes = listOf(
                TransactionType.INCOME,
                TransactionType.EXPENSE,
                TransactionType.TRANSFER
            ),
            period = period,
            accounts = accounts,
            categories = categories
        )
    }

    fun validate(): Boolean {
        if (trnTypes.isEmpty()) return false

        if (period == null) return false

        if (accounts.isEmpty()) return false

        if (categories.isEmpty()) return false

        if (minAmount != null && maxAmount != null) {
            if (minAmount > maxAmount) return false
            if (maxAmount < minAmount) return false
        }

        return true
    }
}

/**
 * The same choice after the lists changed. With everything selected it stays that way, so it
 * also has what was added since.
 */
internal fun ReportFilter.refreshed(
    baseCurrency: String,
    oldAccounts: List<Account>,
    newAccounts: List<Account>,
    oldCategories: List<Category>,
    newCategories: List<Category>
): ReportFilter = copy(
    currency = baseCurrency,
    accounts = refreshedChoice(accounts, oldAccounts, newAccounts) { it.id },
    categories = refreshedChoice(categories, oldCategories, newCategories) { it.id }
)

private fun <T> refreshedChoice(
    chosen: List<T>,
    old: List<T>,
    new: List<T>,
    id: (T) -> Any
): List<T> {
    val ids = chosen.map(id).toSet()
    if (old.all { id(it) in ids }) return new
    // Everything again when all that was chosen is deleted
    return new.filter { id(it) in ids }.ifEmpty { new }
}
