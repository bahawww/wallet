package com.ivy.domain.usecase.goal

import com.ivy.base.time.TimeConverter
import com.ivy.base.time.TimeProvider
import com.ivy.data.db.dao.read.SavingsGoalDao
import com.ivy.data.db.dao.write.WriteSavingsGoalDao
import com.ivy.data.db.entity.SavingsGoalEntity
import com.ivy.data.model.Transaction
import com.ivy.data.repository.TransactionRepository
import com.ivy.domain.money.effectOn
import javax.inject.Inject

class GoalsUseCase @Inject constructor(
    private val goalDao: SavingsGoalDao,
    private val goalWriter: WriteSavingsGoalDao,
    private val transactionRepository: TransactionRepository,
    private val timeProvider: TimeProvider,
    private val timeConverter: TimeConverter,
) {
    /**
     * A goal from version 2.0 starts with what is in its account today, once. Call before Goals is
     * shown.
     */
    suspend fun fillOldGoals() {
        val goals = goalDao.findAll()
        val old = goals.filter { it.saved == null }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER, SavingsGoalEntity::name))
        if (old.isEmpty()) return

        val today = timeProvider.localDateNow()
        val transactions = transactionRepository.findAllWithOpening()
            .filter { it.settled && with(timeConverter) { it.time.toLocalDate() } <= today }
        var last = goals.maxOf { it.orderNum }
        goalWriter.saveMany(
            old.map { goal ->
                goal.copy(
                    saved = transactions.balanceOf(goal).coerceAtMost(goal.amount).coerceAtLeast(0.0),
                    orderNum = if (goal.orderNum == 0) ++last else goal.orderNum,
                )
            }
        )
    }

    private fun List<Transaction>.balanceOf(goal: SavingsGoalEntity): Double {
        val account = setOf(goal.accountId)
        return sumOf { transaction ->
            transaction.effectOn(account) { it.amount.value.toBigDecimal() }
        }.toDouble()
    }
}
