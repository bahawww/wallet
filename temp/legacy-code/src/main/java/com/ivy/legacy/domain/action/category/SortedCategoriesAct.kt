package com.ivy.legacy.domain.action.category

import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.model.TransactionType
import com.ivy.base.time.TimeConverter
import com.ivy.base.time.TimeProvider
import com.ivy.data.model.Category
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.domain.money.DayRange
import com.ivy.domain.money.Entry
import com.ivy.domain.money.MoneyContextUseCase
import com.ivy.domain.money.entries
import com.ivy.domain.usecase.category.CategoryTypesUseCase
import com.ivy.legacy.IvyWalletCtx
import com.ivy.legacy.utils.ioThread
import com.ivy.wallet.domain.data.SortOrder
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject

/**
 * The categories in the order that the user chose, the same everywhere. With a [TransactionType]
 * only those of it, with null the expense categories and then the income categories.
 */
@Suppress("LongParameterList")
class SortedCategoriesAct @Inject constructor(
    private val categoryRepository: CategoryRepository,
    private val categoryTypes: CategoryTypesUseCase,
    private val transactionRepository: TransactionRepository,
    private val moneyContext: MoneyContextUseCase,
    private val sharedPrefs: SharedPrefs,
    private val ivyContext: IvyWalletCtx,
    private val timeProvider: TimeProvider,
    private val timeConverter: TimeConverter,
) {
    suspend operator fun invoke(type: TransactionType?): List<Category> = ioThread {
        val types = categoryTypes()
        val sorted = sort(categoryRepository.findAll().sortedBy { it.orderNum })
        if (type == null) {
            sorted.sortedBy { types[it.id] == TransactionType.INCOME }
        } else {
            sorted.filter { types[it.id] == type }
        }
    }

    /** [categories] are in the custom order, which also decides between equal ones. */
    private suspend fun sort(categories: List<Category>): List<Category> {
        val sortOrder = SortOrder.from(
            sharedPrefs.getInt(SharedPrefs.CATEGORY_SORT_ORDER, SortOrder.DEFAULT.orderNum)
        )
        return when (sortOrder) {
            SortOrder.DEFAULT -> categories
            SortOrder.ALPHABETICAL -> categories.sortedBy { it.name.value.lowercase() }
            // Balance is not offered anymore, it counts as the biggest
            SortOrder.EXPENSES, SortOrder.BALANCE_AMOUNT -> {
                val entries = entriesOfPeriod()
                categories.sortedByDescending { category ->
                    entries[category.id.value].orEmpty()
                        .fold(BigDecimal.ZERO) { sum, entry -> sum + entry.amount }
                }
            }

            SortOrder.FREQUENT -> {
                val entries = entriesOfPeriod()
                categories.sortedByDescending { entries[it.id.value]?.size ?: 0 }
            }
        }
    }

    /** Income and expenses of the selected period, per category. */
    private suspend fun entriesOfPeriod(): Map<UUID?, List<Entry>> {
        val context = moneyContext()
        val period = ivyContext.selectedPeriod.toRange(
            startDateOfMonth = ivyContext.startDayOfMonth,
            timeConverter = timeConverter,
            timeProvider = timeProvider,
        )
        val days = DayRange(
            from = period.from?.let(context.dayOf) ?: LocalDate.MIN,
            to = period.to?.let(context.dayOf) ?: LocalDate.MAX,
        )
        return transactionRepository.findAll()
            .entries(
                today = context.today,
                knownCategories = context.knownCategories,
                dayOf = context.dayOf,
                toBase = context.toBase,
            )
            .filter { it.day in days }
            .groupBy { it.category }
    }
}
