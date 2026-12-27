package com.ivy.domain.usecase.category

import com.ivy.base.model.TransactionType
import com.ivy.data.db.dao.read.TransactionDao
import com.ivy.data.model.CategoryId
import com.ivy.data.repository.CategoryRepository
import javax.inject.Inject

/**
 * Whether a category is for income or expense. One without a stored type is guessed from how it was
 * used. The guess is not written: saving the category from its form does that.
 */
class CategoryTypesUseCase @Inject constructor(
    private val categoryRepository: CategoryRepository,
    private val transactionDao: TransactionDao,
) {
    suspend operator fun invoke(): Map<CategoryId, TransactionType> {
        val used = transactionDao.typeCounts().associateBy { it.categoryId }
        return categoryRepository.findAll().associate { category ->
            category.id to (category.type ?: guess(used[category.id.value]?.run { income > expense }))
        }
    }

    private fun guess(isMostlyIncome: Boolean?): TransactionType =
        if (isMostlyIncome == true) TransactionType.INCOME else TransactionType.EXPENSE
}
