package com.ivy.domain.usecase.planned

import com.ivy.base.time.TimeConverter
import com.ivy.base.time.TimeProvider
import com.ivy.data.model.Expense
import com.ivy.data.repository.TransactionRepository
import javax.inject.Inject

/** The nearest bill to pay from today on. Skipped and paid ones are none. */
class NextPlannedPayment @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val timeProvider: TimeProvider,
    private val timeConverter: TimeConverter,
) {
    suspend operator fun invoke(): Expense? {
        val today = timeProvider.localDateNow()
        return transactionRepository.findAll()
            .filterIsInstance<Expense>()
            .filter { !it.settled && with(timeConverter) { it.time.toLocalDate() } >= today }
            .minByOrNull { it.time }
    }
}
