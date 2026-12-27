package com.ivy.domain.usecase.transaction

import com.ivy.data.model.Transaction
import com.ivy.data.repository.TransactionRepository
import com.ivy.domain.money.MoneyContextUseCase
import com.ivy.domain.money.TransactionFilter
import com.ivy.domain.money.matching
import javax.inject.Inject

/** Also what is not paid yet: screens and PDF keep only what happened, CSV takes all. */
class FilterTransactions @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val moneyContext: MoneyContextUseCase,
) {
    /** [from] is a list that is already read. */
    suspend operator fun invoke(
        filter: TransactionFilter,
        from: List<Transaction>? = null,
    ): List<Transaction> {
        val context = moneyContext()
        return (from ?: transactionRepository.findAll()).matching(
            filter = filter,
            knownCategories = context.knownCategories,
            dayOf = context.dayOf,
            toBase = context.toBase,
            decimals = context.decimals,
        )
    }
}
