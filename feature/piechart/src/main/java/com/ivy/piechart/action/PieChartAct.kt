package com.ivy.piechart.action

import com.ivy.base.legacy.Transaction
import com.ivy.base.legacy.stringRes
import com.ivy.base.model.TransactionType
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.IconAsset
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.repository.CategoryRepository
import com.ivy.frp.action.FPAction
import com.ivy.legacy.data.model.FromToTimeRange
import com.ivy.legacy.datamodel.Account
import com.ivy.piechart.CategoryAmount
import com.ivy.piechart.CategoryTotals
import com.ivy.ui.R
import com.ivy.wallet.domain.action.account.AccountsAct
import com.ivy.wallet.domain.action.category.LegacyCategoryIncomeWithAccountFiltersAct
import com.ivy.wallet.domain.action.transaction.LegacyCalcTrnsIncomeExpenseAct
import com.ivy.wallet.domain.action.transaction.TrnsWithRangeAndAccFiltersAct
import com.ivy.wallet.domain.pure.data.IncomeExpenseTransferPair
import java.util.UUID
import javax.inject.Inject
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** The category of the transfers of an account. It is not saved anywhere. */
internal val TransferCategoryId = CategoryId(UUID(0L, 1L))

/** The income and the expenses of the categories. Both come from one read of the transactions. */
class PieChartAct @Inject constructor(
    private val accountsAct: AccountsAct,
    private val trnsWithRangeAndAccFiltersAct: TrnsWithRangeAndAccFiltersAct,
    private val calcTrnsIncomeExpenseAct: LegacyCalcTrnsIncomeExpenseAct,
    private val categoryRepository: CategoryRepository,
    private val categoryIncomeWithAccountFiltersAct: LegacyCategoryIncomeWithAccountFiltersAct,
) : FPAction<PieChartAct.Input, PieChartAct.Output>() {

    private val accountTransfersCategory =
        Category(
            name = NotBlankTrimmedString.unsafe(stringRes(R.string.k3_common_transfer)),
            color = ColorInt(0),
            icon = IconAsset.unsafe("transfer"),
            id = TransferCategoryId,
            orderNum = 0.0,
        )

    override suspend fun Input.compose(): suspend () -> Output = suspend {
        val accounts = usableAccounts(accountIdFilterList)
        val accountIds = accounts.map { it.id }
        val transactions = existingTransactions.ifEmpty {
            trnsWithRangeAndAccFiltersAct(
                TrnsWithRangeAndAccFiltersAct.Input(
                    range = range,
                    accountIdFilterSet = accountIds.toHashSet()
                )
            )
        }
        val sums = calcTrnsIncomeExpenseAct(
            LegacyCalcTrnsIncomeExpenseAct.Input(
                transactions = transactions,
                accounts = accounts,
                baseCurrency = baseCurrency
            )
        )
        val categories = categorySums(transactions, accounts)

        Output(
            expenses = totalsOf(TransactionType.EXPENSE, sums, categories, transactions),
            income = totalsOf(TransactionType.INCOME, sums, categories, transactions),
            accountIds = accountIds.toImmutableList()
        )
    }

    private suspend fun usableAccounts(accountIdFilterList: List<UUID>): List<Account> {
        val all = accountsAct(Unit)
        // Without a filter all accounts count, also those out of the total
        return if (accountIdFilterList.isEmpty()) {
            all
        } else {
            all.filter { it.id in accountIdFilterList }
        }
    }

    private class CategorySums(
        val category: Category?,
        val transactions: List<Transaction>,
        val sums: IncomeExpenseTransferPair,
    )

    private suspend fun Input.categorySums(
        transactions: List<Transaction>,
        accounts: List<Account>,
    ): List<CategorySums> {
        val categories = categoryRepository.findAll()
        val categoryIds = categories.mapTo(HashSet()) { it.id.value }
        // Transactions of deleted categories are in the total, so they are shown as unspecified
        val byCategory = transactions
            .map { if (it.categoryId in categoryIds) it else it.copy(categoryId = null) }
            .groupBy { it.categoryId }

        return (categories + null).mapNotNull { category ->
            val own = byCategory[category?.id?.value] ?: return@mapNotNull null
            CategorySums(
                category = category,
                transactions = own,
                sums = categoryIncomeWithAccountFiltersAct(
                    LegacyCategoryIncomeWithAccountFiltersAct.Input(
                        transactions = own,
                        accountFilterList = accounts,
                        category = category,
                        baseCurrency = baseCurrency
                    )
                )
            )
        }
    }

    private fun Input.totalsOf(
        type: TransactionType,
        sums: IncomeExpenseTransferPair,
        categories: List<CategorySums>,
        transactions: List<Transaction>,
    ): CategoryTotals {
        val amounts = categories.map {
            CategoryAmount(
                category = it.category,
                amount = it.sums.of(type),
                associatedTransactions = if (existingTransactions.isEmpty()) {
                    emptyList()
                } else {
                    it.transactions.filter { transaction -> transaction.type == type }
                },
                isCategoryUnspecified = it.category == null
            )
        }
        val transfers = sums.transfersOf(type).takeIf { showAccountTransfersCategory && sums.hasTransfers() }
        return CategoryTotals(
            total = sums.of(type) + if (treatTransferAsIncExp) sums.transfersOf(type) else 0.0,
            categories = (amounts + listOfNotNull(transfers?.let { accountTransfers(type, it, transactions) }))
                // A part of a chart can not be less than nothing
                .filter { it.amount > 0.0 }
                .sortedByDescending { it.amount }
                .toImmutableList()
        )
    }

    private fun Input.accountTransfers(
        type: TransactionType,
        amount: Double,
        transactions: List<Transaction>,
    ): CategoryAmount = CategoryAmount(
        category = accountTransfersCategory,
        amount = amount,
        associatedTransactions = transactions.filter {
            it.type == TransactionType.TRANSFER && accountIdFilterList.contains(
                if (type == TransactionType.EXPENSE) it.accountId else it.toAccountId
            )
        },
        isCategoryUnspecified = true
    )

    private fun IncomeExpenseTransferPair.of(type: TransactionType): Double =
        (if (type == TransactionType.INCOME) income else expense).toDouble()

    private fun IncomeExpenseTransferPair.transfersOf(type: TransactionType): Double =
        (if (type == TransactionType.INCOME) transferIncome else transferExpense).toDouble()

    private fun IncomeExpenseTransferPair.hasTransfers(): Boolean =
        transferIncome.signum() != 0 || transferExpense.signum() != 0

    data class Input(
        val baseCurrency: String,
        val range: FromToTimeRange,
        val accountIdFilterList: List<UUID>,
        val treatTransferAsIncExp: Boolean = false,
        val showAccountTransfersCategory: Boolean = treatTransferAsIncExp,
        val existingTransactions: List<Transaction> = emptyList(),
    )

    data class Output(
        val expenses: CategoryTotals,
        val income: CategoryTotals,
        /** The accounts that the amounts are of. */
        val accountIds: ImmutableList<UUID>,
    )
}
