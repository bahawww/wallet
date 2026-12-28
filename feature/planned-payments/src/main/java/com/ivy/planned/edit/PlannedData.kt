package com.ivy.planned.edit

import com.ivy.base.model.TransactionType
import com.ivy.data.model.Account
import com.ivy.data.model.Category
import com.ivy.data.model.Tag
import com.ivy.data.repository.TagRepository
import com.ivy.domain.usecase.account.AccountOrder
import com.ivy.legacy.domain.action.category.SortedCategoriesAct
import com.ivy.planned.list.BillsData
import com.ivy.planned.list.BillsLoader
import java.util.UUID
import javax.inject.Inject

/** What one load read for the screen. */
internal data class PlannedRefs(
    val bills: BillsData,
    /** In the order of the AccountSheet, the first is the account of a new payment. */
    val accounts: List<Account>,
    val expenses: List<Category>,
    val incomes: List<Category>,
    val tags: List<Tag>,
    /** The tags of each rule. */
    val tagged: Map<UUID, Set<UUID>>,
    /** On how many transactions each tag is. */
    val uses: Map<UUID, Int>,
)

internal fun PlannedRefs.categories(type: TransactionType): List<Category> =
    if (type == TransactionType.INCOME) incomes else expenses

class PlannedLoader @Inject constructor(
    private val billsLoader: BillsLoader,
    private val accountOrder: AccountOrder,
    private val sortedCategories: SortedCategoriesAct,
    private val tagRepository: TagRepository,
) {
    internal suspend fun load(): PlannedRefs {
        val bills = billsLoader.load()
        val tags = tagRepository.findAll()
        val associations = tagRepository.findByAllTagsForAssociations()
            .mapKeys { it.key.value }
            .mapValues { (_, list) -> list.map { it.id.value }.toSet() }
        val rules = bills.rules.map { it.id }.toSet()
        val transactions = bills.transactions.map { it.id.value }.toSet()
        return PlannedRefs(
            bills = bills,
            accounts = accountOrder.sorted(bills.accounts.values.toList(), balances = null, newApp = false),
            expenses = sortedCategories(TransactionType.EXPENSE),
            incomes = sortedCategories(TransactionType.INCOME),
            tags = tags,
            tagged = associations.filterKeys { it in rules },
            uses = associations.filterKeys { it in transactions }
                .values.flatten()
                .groupingBy { it }
                .eachCount(),
        )
    }
}
