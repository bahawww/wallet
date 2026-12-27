package com.ivy.domain.usecase.account

import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.model.TransactionType
import com.ivy.base.time.TimeConverter
import com.ivy.base.time.TimeProvider
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.db.dao.read.TransactionDao
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.openingId
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.repository.TransactionRepository
import com.ivy.data.repository.mapper.TransactionMapper
import com.ivy.domain.money.openingFor
import com.ivy.domain.money.openingTransaction
import java.math.BigDecimal
import java.time.Instant
import javax.inject.Inject

/**
 * The opening balance is a transaction of its own that counts in balances only. [setBalance] is for
 * a new account and for "Isi saldo". Changing the balance of an account that has one already is a
 * transaction "Penyesuaian saldo" instead.
 */
class OpeningBalanceUseCase @Inject constructor(
    private val transactionDao: TransactionDao,
    private val transactionMapper: TransactionMapper,
    private val transactionRepository: TransactionRepository,
    private val dataObserver: DataObserver,
    private val sharedPrefs: SharedPrefs,
    private val timeProvider: TimeProvider,
    private val timeConverter: TimeConverter,
) {
    /** Makes the balance of [account] today [target], in the currency of the account. */
    suspend fun setBalance(account: Account, target: BigDecimal, title: NotBlankTrimmedString) {
        write(account, target, title)
        markFilled(account.id)
        dataObserver.post(DataWriteEvent.TransactionsChange)
    }

    /**
     * Adds [delta] to the opening balance. Safe inside a database transaction: it tells nobody, so
     * the caller posts the change after it.
     */
    suspend fun add(account: Account, delta: BigDecimal, title: NotBlankTrimmedString) {
        val old = transactionDao.findById(openingId(account.id).value)?.takeUnless { it.isDeleted }
        val amount = old?.amount?.toBigDecimal() ?: BigDecimal.ZERO
        val signed = if (old?.type == TransactionType.EXPENSE) amount.negate() else amount
        save(account, signed + delta, title, old?.dateTime)
    }

    /** Only the row, so it can be part of a database transaction. */
    internal suspend fun write(account: Account, target: BigDecimal, title: NotBlankTrimmedString) {
        // Only the rows of this account: nothing here may wait for a lock inside a transaction
        val rows = transactionDao.findAllByAccount(account.id.value) +
            transactionDao.findAllTransfersToAccount(account.id.value)
        val transactions = rows.distinctBy { it.id }
            .mapNotNull { with(transactionMapper) { it.toDomain() }.getOrNull() }
        val amount = transactions.openingFor(account, target, timeProvider.localDateNow()) {
            with(timeConverter) { it.toLocalDate() }
        }
        val old = transactionDao.findById(openingId(account.id).value)
        save(account, amount, title, old?.dateTime)
    }

    internal fun markFilled(account: AccountId) {
        val without = sharedPrefs.getString(SharedPrefs.ACCOUNTS_WITHOUT_BALANCE, "").orEmpty()
            .split(",")
            .filter { it.isNotEmpty() }
        val id = account.value.toString()
        if (id in without) {
            sharedPrefs.putString(
                SharedPrefs.ACCOUNTS_WITHOUT_BALANCE,
                (without - id).joinToString(","),
            )
        }
    }

    private suspend fun save(
        account: Account,
        amount: BigDecimal,
        title: NotBlankTrimmedString,
        created: Instant?,
    ) {
        val transaction = openingTransaction(account, amount, title, created ?: timeProvider.utcNow())
        if (transaction == null) {
            transactionRepository.deleteById(openingId(account.id))
        } else {
            transactionRepository.save(transaction)
        }
    }
}
