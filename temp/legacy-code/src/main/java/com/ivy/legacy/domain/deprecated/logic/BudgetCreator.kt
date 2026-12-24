package com.ivy.legacy.domain.deprecated.logic

import com.ivy.data.db.dao.read.BudgetDao
import com.ivy.data.db.dao.write.WriteBudgetDao
import com.ivy.legacy.datamodel.Budget
import com.ivy.legacy.datamodel.temp.toLegacyDomain
import com.ivy.legacy.domain.action.budget.CurrentBudgetsAct
import com.ivy.wallet.domain.deprecated.logic.model.CreateBudgetData
import com.ivy.wallet.domain.pure.util.nextOrderNum
import javax.inject.Inject

class BudgetCreator @Inject constructor(
    private val budgetDao: BudgetDao,
    private val budgetWriter: WriteBudgetDao,
    private val currentBudgetsAct: CurrentBudgetsAct,
) {
    suspend fun createBudget(data: CreateBudgetData) {
        val name = data.name
        if (name.isBlank()) return
        if (data.amount <= 0) return

        val budget = Budget(
            name = name.trim(),
            amount = data.amount,
            categoryIdsSerialized = data.categoryIdsSerialized,
            accountIdsSerialized = data.accountIdsSerialized,
            orderId = budgetDao.findMaxOrderNum().nextOrderNum(),
            isSynced = false,
            period = data.period,
            rolloverSince = null,
            rolloverBase = 0.0,
        )
        budgetWriter.save(budget.withRollover(data.rollover, saved = null).toEntity())
    }

    suspend fun editBudget(updatedBudget: Budget, rollover: Boolean) {
        if (updatedBudget.name.isBlank()) return
        if (updatedBudget.amount <= 0.0) return

        val saved = budgetDao.findById(updatedBudget.id)?.toLegacyDomain()
        budgetWriter.save(
            updatedBudget.withRollover(rollover, saved).toEntity().copy(
                isSynced = false
            )
        )
    }

    suspend fun deleteBudget(budget: Budget) {
        budgetWriter.deleteById(budget.id)
    }

    /** A change must not rewrite the past, so what the [saved] budget carried until now is kept. */
    private suspend fun Budget.withRollover(rollover: Boolean, saved: Budget?): Budget = when {
        !rollover -> copy(rolloverSince = null, rolloverBase = 0.0)

        // The rest of a week is not the rest of a month
        saved?.rolloverSince == null || saved.period != period -> copy(
            rolloverSince = currentBudgetsAct.currentStart(period).toEpochDay(),
            rolloverBase = 0.0,
        )

        countsLike(saved) -> copy(
            rolloverSince = saved.rolloverSince,
            rolloverBase = saved.rolloverBase,
        )

        else -> {
            val current = currentBudgetsAct.currentPeriod(saved)
            copy(rolloverSince = current.start.toEpochDay(), rolloverBase = current.carried)
        }
    }

    private fun Budget.countsLike(other: Budget): Boolean = amount == other.amount &&
        parseAccountIds().toSet() == other.parseAccountIds().toSet() &&
        parseCategoryIds().toSet() == other.parseCategoryIds().toSet()
}
