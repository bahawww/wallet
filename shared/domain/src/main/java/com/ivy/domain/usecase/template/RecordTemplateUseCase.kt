package com.ivy.domain.usecase.template

import com.ivy.base.model.TransactionType
import com.ivy.base.time.TimeProvider
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.db.dao.read.TransactionTemplateDao
import com.ivy.data.db.entity.TransactionEntity
import com.ivy.data.db.entity.TransactionTemplateEntity
import com.ivy.data.model.AccountId
import com.ivy.data.model.CategoryId
import com.ivy.data.model.Transaction
import com.ivy.data.model.TransactionId
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.data.repository.mapper.TransactionMapper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import timber.log.Timber
import java.time.Duration
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

sealed interface RecordResult {
    @Suppress("DataClassTypedIDs") // it is typed
    data class Recorded(val id: TransactionId) : RecordResult

    /** The second tap of a double tap. */
    data object Ignored : RecordResult

    /** The template has no amount: nothing is written, the form asks for it. */
    data object NeedsAmount : RecordResult

    /** The template or its account is gone, what arrives is unknown, or the write failed. */
    data object NotRecorded : RecordResult
}

/** Records an entry from a template, for the app and for the widget. */
@Singleton
class RecordTemplateUseCase @Inject constructor(
    private val templateDao: TransactionTemplateDao,
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val transactionRepository: TransactionRepository,
    private val transactionMapper: TransactionMapper,
    private val dataObserver: DataObserver,
    private val timeProvider: TimeProvider,
) {
    private class Handled(val templateId: UUID, val at: Instant)

    private val mutex = Mutex()
    private var last: Handled? = null

    /**
     * A tap counts when the same template was not recorded or undone in the last second. The second
     * starts when the write ends: taps that pile up while a widget wakes the app are one tap.
     */
    @Suppress("TooGenericExceptionCaught")
    suspend fun record(templateId: UUID): RecordResult = mutex.withLock {
        if (isDoubleTap(templateId)) return RecordResult.Ignored
        try {
            val template = templateDao.findById(templateId) ?: return RecordResult.NotRecorded
            // Not remembered as a tap: the form opens, and it can be tapped again right away
            if (needsAmount(template)) return RecordResult.NeedsAmount
            val transaction = transactionOf(template) ?: return RecordResult.NotRecorded
            transactionRepository.save(transaction)
            last = Handled(templateId, timeProvider.utcNow())
            dataObserver.post(DataWriteEvent.TransactionsChange)
            RecordResult.Recorded(transaction.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Cannot record a template")
            RecordResult.NotRecorded
        }
    }

    /** Returns false when the entry could not be deleted. */
    @Suppress("TooGenericExceptionCaught")
    suspend fun undo(id: TransactionId): Boolean = mutex.withLock {
        try {
            transactionRepository.deleteById(id)
            last = last?.let { Handled(it.templateId, timeProvider.utcNow()) }
            dataObserver.post(DataWriteEvent.TransactionsChange)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Cannot undo a recorded template")
            false
        }
    }

    private fun isDoubleTap(templateId: UUID): Boolean {
        val handled = last?.takeIf { it.templateId == templateId } ?: return false
        val passed = Duration.between(handled.at, timeProvider.utcNow())
        // Negative after the clock was set back
        return !passed.isNegative && passed < DoubleTapWindow
    }

    private suspend fun needsAmount(template: TransactionTemplateEntity): Boolean {
        if (template.amount != 0.0) return false
        val accounts = listOfNotNull(
            template.accountId,
            template.toAccountId.takeIf { template.type == TransactionType.TRANSFER },
        )
        val isTransferWithoutTarget =
            template.type == TransactionType.TRANSFER && template.toAccountId == null
        return !isTransferWithoutTarget &&
            accounts.all { accountRepository.findById(AccountId(it)) != null }
    }

    private suspend fun transactionOf(template: TransactionTemplateEntity): Transaction? {
        val entity = TransactionEntity(
            id = UUID.randomUUID(),
            type = template.type,
            title = template.title,
            description = template.description,
            amount = template.amount,
            accountId = template.accountId,
            toAccountId = template.toAccountId,
            toAmount = if (template.type == TransactionType.TRANSFER) {
                receivedAmount(template) ?: return null
            } else {
                null
            },
            categoryId = template.categoryId
                ?.takeIf { categoryRepository.findById(CategoryId(it)) != null },
            dateTime = timeProvider.utcNow(),
        )
        return with(transactionMapper) { entity.toDomain() }
            .onLeft { Timber.w("Cannot record a template: %s", it) }
            .getOrNull()
    }

    /** What arrives is what the user saved, never a rate that they did not see. */
    private suspend fun receivedAmount(template: TransactionTemplateEntity): Double? {
        val from = accountRepository.findById(AccountId(template.accountId))
        val to = template.toAccountId?.let { accountRepository.findById(AccountId(it)) }
        return when {
            from == null || to == null -> null
            from.asset == to.asset -> template.amount
            else -> template.toAmount?.takeIf { it > 0 }
        }
    }

    private companion object {
        val DoubleTapWindow: Duration = Duration.ofSeconds(1)
    }
}
