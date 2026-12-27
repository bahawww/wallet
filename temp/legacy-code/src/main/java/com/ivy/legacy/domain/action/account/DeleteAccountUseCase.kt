package com.ivy.legacy.domain.action.account

import android.content.Context
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.time.TimeConverter
import com.ivy.base.time.TimeProvider
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.db.DatabaseTransaction
import com.ivy.data.db.dao.read.TransactionDao
import com.ivy.data.db.dao.write.WriteAccountDao
import com.ivy.data.db.dao.write.WritePlannedPaymentRuleDao
import com.ivy.data.db.dao.write.WriteSavingsGoalDao
import com.ivy.data.db.dao.write.WriteTransactionTemplateDao
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.TransactionId
import com.ivy.data.model.feeId
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.data.repository.mapper.TransactionMapper
import com.ivy.domain.money.effectOn
import com.ivy.domain.money.happened
import com.ivy.domain.usecase.account.OpeningBalanceUseCase
import com.ivy.ui.R
import com.ivy.wallet.domain.deprecated.logic.PlannedPaymentsLogic
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import javax.inject.Inject

/**
 * Deletes an account with everything in it, all in one database transaction. The balances of the
 * other accounts don't change: what the deleted rows did to them goes to their opening balance.
 */
@Suppress("LongParameterList")
class DeleteAccountUseCase @Inject constructor(
    private val databaseTransaction: DatabaseTransaction,
    private val accountRepository: AccountRepository,
    private val accountWriter: WriteAccountDao,
    private val transactionRepository: TransactionRepository,
    private val transactionDao: TransactionDao,
    private val transactionMapper: TransactionMapper,
    private val ruleWriter: WritePlannedPaymentRuleDao,
    private val goalWriter: WriteSavingsGoalDao,
    private val templateWriter: WriteTransactionTemplateDao,
    private val openingBalance: OpeningBalanceUseCase,
    private val plannedPaymentsLogic: PlannedPaymentsLogic,
    private val sharedPrefs: SharedPrefs,
    private val dataObserver: DataObserver,
    private val timeProvider: TimeProvider,
    private val timeConverter: TimeConverter,
    @ApplicationContext
    private val context: Context,
) {
    suspend operator fun invoke(id: AccountId) {
        val title = NotBlankTrimmedString.unsafe(context.getString(R.string.k3_account_opening))
        // Nothing in the database transaction may wait for the lock of the accounts
        val others = accountRepository.findAll().filter { it.id != id }
        // It reads the transactions that are deleted below
        plannedPaymentsLogic.dismissRemindersOfAccount(id.value)

        try {
            databaseTransaction.run {
                keepBalances(others, deleted = id, title = title)
                transactionRepository.deleteAllByAccountId(id)
                ruleWriter.deletedByAccountId(id.value)
                goalWriter.deleteByAccountId(id.value)
                templateWriter.deleteAllByAccountId(id.value)
                accountWriter.deleteById(id.value)
            }
        } finally {
            withContext(NonCancellable) { accountRepository.invalidateMemo() }
        }

        forget(id)
        dataObserver.post(DataWriteEvent.AllDataChange)
        dataObserver.post(DataWriteEvent.TransactionsChange)
    }

    /** Call before the rows are deleted: transfers of the account and fees of its entries. */
    private suspend fun keepBalances(
        others: List<Account>,
        deleted: AccountId,
        title: NotBlankTrimmedString,
    ) {
        val own = transactionDao.findAllByAccount(deleted.value) +
            transactionDao.findAllTransfersToAccount(deleted.value)
        // A fee can be in another account than its transaction, and is deleted with it
        val fees = own.mapNotNull { transactionDao.findById(TransactionId(it.id).feeId().value) }
        val gone = (own + fees.filterNot { it.isDeleted })
            .distinctBy { it.id }
            .mapNotNull { with(transactionMapper) { it.toDomain() }.getOrNull() }
            .filter { transaction ->
                transaction.happened(timeProvider.localDateNow()) {
                    with(timeConverter) { it.toLocalDate() }
                }
            }

        others.forEach { account ->
            val effect = gone.fold(BigDecimal.ZERO) { sum, transaction ->
                sum + transaction.effectOn(setOf(account.id.value)) { it.amount.value.toBigDecimal() }
            }
            if (effect.signum() != 0) {
                openingBalance.add(account, effect, title)
            }
        }
    }

    private fun forget(id: AccountId) {
        val account = id.value.toString()
        sharedPrefs.remove(SharedPrefs.ACCOUNT_TYPE_PREFIX + account)
        val without = sharedPrefs.getString(SharedPrefs.ACCOUNTS_WITHOUT_BALANCE, "").orEmpty()
            .split(",")
            .filter { it.isNotEmpty() }
        if (account in without) {
            sharedPrefs.putString(
                SharedPrefs.ACCOUNTS_WITHOUT_BALANCE,
                (without - account).joinToString(","),
            )
        }
    }
}
