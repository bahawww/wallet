package com.ivy.wallet.domain.action.account

import com.ivy.data.model.AccountId
import com.ivy.data.model.Transaction
import com.ivy.data.model.isOpening
import com.ivy.data.model.openingId
import com.ivy.data.repository.TransactionRepository
import com.ivy.frp.action.FPAction
import com.ivy.wallet.domain.pure.data.ClosedTimeRange
import java.util.UUID
import javax.inject.Inject

class AccTrnsAct @Inject constructor(
    private val transactionRepository: TransactionRepository
) : FPAction<AccTrnsAct.Input, List<Transaction>>() {
    override suspend fun Input.compose(): suspend () -> List<Transaction> = suspend {
        io {
            // A balance of any day has the opening balance, also one older than it
            val opening = if (withOpening) {
                transactionRepository.findById(openingId(AccountId(accountId)))
            } else {
                null
            }
            (transactionRepository.findAllByAccountAndBetween(
                accountId = AccountId(accountId),
                startDate = range.from,
                endDate = range.to
            ) + transactionRepository.findAllToAccountAndBetween(
                toAccountId = AccountId(accountId),
                startDate = range.from,
                endDate = range.to
            ) + listOfNotNull(opening))
                .filter { withOpening || !it.id.isOpening }
                .distinctBy { it.id }
                .sortedByDescending { it.time }
        }
    }

    @Suppress("DataClassDefaultValues")
    class Input(
        val accountId: UUID,
        val range: ClosedTimeRange,
        /** Only for a balance: an opening balance is no entry and in no list. */
        val withOpening: Boolean = false
    )
}
