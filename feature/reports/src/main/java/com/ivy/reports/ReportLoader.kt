package com.ivy.reports

import com.ivy.base.model.TransactionType
import com.ivy.data.db.dao.read.PlannedPaymentRuleDao
import com.ivy.data.model.AccountId
import com.ivy.data.model.CategoryId
import com.ivy.data.model.TagId
import com.ivy.data.model.Transaction
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.TagRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.domain.money.MoneyContext
import com.ivy.domain.money.MoneyContextUseCase
import com.ivy.domain.money.TransactionFilter
import com.ivy.domain.usecase.category.CategoryTypesUseCase
import com.ivy.domain.usecase.transaction.FilterTransactions
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.ui.kit.kitInterval
import com.ivy.legacy.ui.kit.toUi
import com.ivy.ui.kit.filter.FilterChoices
import com.ivy.ui.kit.model.KitInterval
import com.ivy.wallet.domain.action.account.AccountsAct
import kotlinx.collections.immutable.ImmutableList
import java.util.UUID
import javax.inject.Inject

/** Everything that one report is made of, read at once. */
class ReportData(
    val money: MoneyContext,
    /** Without the opening balances. */
    val transactions: List<Transaction>,
    val accounts: ImmutableList<Account>,
    val domainAccounts: List<com.ivy.data.model.Account>,
    val choices: FilterChoices,
    val names: ReportNames,
    val categoriesById: Map<CategoryId, com.ivy.data.model.Category>,
    /** How often the rule of a planned payment repeats. */
    val intervals: Map<UUID, KitInterval?>,
) {
    val accountsById: Map<AccountId, com.ivy.data.model.Account> get() = domainAccounts.associateBy { it.id }
}

class ReportLoader @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val accountsAct: AccountsAct,
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val categoryTypes: CategoryTypesUseCase,
    private val tagRepository: TagRepository,
    private val ruleDao: PlannedPaymentRuleDao,
    private val moneyContext: MoneyContextUseCase,
    private val filterTransactions: FilterTransactions,
) {
    suspend fun load(): ReportData {
        val transactions = transactionRepository.findAll()
        val categories = categoryRepository.findAll()
        val types = categoryTypes()
        val tags = tagRepository.findAll()
        val accounts = accountRepository.findAll()
        val uses = transactions.flatMap { it.tags }.groupingBy { it }.eachCount()
        return ReportData(
            money = moneyContext(),
            transactions = transactions,
            accounts = accountsAct(Unit),
            domainAccounts = accounts,
            choices = FilterChoices(
                categories = categories.map { it.toUi(types[it.id] ?: TransactionType.EXPENSE) },
                accounts = accounts.map { it.toUi() },
                tags = tags.map { it.toUi(uses[it.id] ?: 0) },
            ),
            names = ReportNames(
                categories = categories.associate { it.id.value to it.name.value },
                tags = tags.associate { it.id.value to it.name.value },
            ),
            categoriesById = categories.associateBy { it.id },
            intervals = ruleDao.findAll().associate {
                it.id to kitInterval(it.intervalN, it.intervalType, it.oneTime)
            },
        )
    }

    /** Also what is planned, in the order of [from]. */
    suspend fun filtered(filter: TransactionFilter, from: List<Transaction>): List<Transaction> {
        // The tags are asked as in 2.0, from what is stored about them
        val wanted = filter.tags.takeIf { it.isNotEmpty() }?.let { tagged(it) }
        val unwanted = filter.withoutTags.takeIf { it.isNotEmpty() }?.let { tagged(it) }.orEmpty()
        return filterTransactions(
            filter = filter.copy(tags = emptySet(), withoutTags = emptySet()),
            from = from.filter {
                (wanted == null || it.id.value in wanted) && it.id.value !in unwanted
            },
        )
    }

    private suspend fun tagged(tags: Set<UUID>): Set<UUID> =
        tagRepository.findByAllAssociatedIdForTagId(tags.map(::TagId)).values
            .flatMap { associations -> associations.map { it.associatedId.value } }
            .toSet()
}
