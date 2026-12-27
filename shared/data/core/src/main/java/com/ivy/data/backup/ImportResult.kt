package com.ivy.data.backup

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import java.util.UUID

@Suppress("DataClassDefaultValues")
data class ImportResult(
    val rowsFound: Int,
    val transactionsImported: Int,
    val accountsImported: Int,
    val categoriesImported: Int,
    val failedRows: ImmutableList<CSVRow>,
    val duplicateRows: Int = 0,
    /** In the order of [failedRows]: "amount", "date", "type" or "account". */
    val failedReasons: List<String> = emptyList(),
    val duplicates: ImmutableList<CSVRow> = persistentListOf(),
    val createdAccounts: List<UUID> = emptyList(),
    val createdCategories: List<UUID> = emptyList(),
    val createdTransactions: List<UUID> = emptyList(),
)
