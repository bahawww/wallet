package com.ivy.reports

import com.ivy.base.legacy.TransactionHistoryItem
import com.ivy.data.model.Category
import com.ivy.data.model.Tag
import com.ivy.legacy.datamodel.Account
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Suppress("DataClassDefaultValues")
data class ReportScreenState(
    val baseCurrency: String = "",
    val total: ReportTotal = ReportTotal.Nothing,
    val income: Double = 0.0,
    val expenses: Double = 0.0,
    val upcomingIncome: Double = 0.0,
    val upcomingExpenses: Double = 0.0,
    val overdueIncome: Double = 0.0,
    val overdueExpenses: Double = 0.0,
    val history: ImmutableList<TransactionHistoryItem> = persistentListOf(),
    val upcomingTransactions: ImmutableList<com.ivy.base.legacy.Transaction> = persistentListOf(),
    val overdueTransactions: ImmutableList<com.ivy.base.legacy.Transaction> = persistentListOf(),
    val categories: ImmutableList<Category> = persistentListOf(),
    val accounts: ImmutableList<Account> = persistentListOf(),
    val upcomingExpanded: Boolean = false,
    val overdueExpanded: Boolean = false,
    /** Null until the first report */
    val filter: ReportFilter? = null,
    /** False before the user records the first one */
    val hasTransactions: Boolean = true,
    val loading: Boolean = false,
    val transactions: ImmutableList<com.ivy.base.legacy.Transaction> = persistentListOf(),
    val filterSheetVisible: Boolean = false,
    /** What the filter sheet edits. The report follows when the user applies it */
    val draft: ReportFilter? = null,
    /** How many transactions the draft lets through */
    val matches: Int = 0,
    val tags: ImmutableList<Tag> = persistentListOf(),
    /** The tags of a search in the tag sheet */
    val foundTags: ImmutableList<Tag> = persistentListOf(),
    val showAccountColorsInTransactions: Boolean = false
)
