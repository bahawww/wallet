package com.ivy.templates

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.lifecycle.viewModelScope
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.model.TransactionType
import com.ivy.data.db.dao.read.TransactionDao
import com.ivy.data.db.dao.write.WriteTransactionTemplateDao
import com.ivy.data.db.entity.TransactionTemplateEntity
import com.ivy.data.model.Account
import com.ivy.data.model.Category
import com.ivy.data.repository.AccountRepository
import com.ivy.domain.usecase.account.AccountOrder
import com.ivy.domain.usecase.template.TemplatesUseCase
import com.ivy.legacy.domain.action.category.SortedCategoriesAct
import com.ivy.ui.ComposeViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
import javax.inject.Inject
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch
import timber.log.Timber
import kotlin.coroutines.cancellation.CancellationException

@Stable
@HiltViewModel
class EditTemplateViewModel @Inject constructor(
    private val templatesUseCase: TemplatesUseCase,
    private val templateWriter: WriteTransactionTemplateDao,
    private val transactionDao: TransactionDao,
    private val accountRepository: AccountRepository,
    private val accountOrder: AccountOrder,
    private val sortedCategories: SortedCategoriesAct,
    private val sharedPrefs: SharedPrefs,
    private val trash: TemplateTrash,
) : ComposeViewModel<EditTemplateState, EditTemplateEvent>() {
    private var initial by mutableStateOf<TransactionTemplateEntity?>(null)
    private var accounts by mutableStateOf<ImmutableList<Account>>(persistentListOf())
    private var expenses by mutableStateOf<ImmutableList<Category>>(persistentListOf())
    private var incomes by mutableStateOf<ImmutableList<Category>>(persistentListOf())
    private var categories by mutableStateOf<ImmutableList<Category>>(persistentListOf())
    private var message by mutableStateOf<EditTemplateMessage?>(null)

    @Composable
    override fun uiState(): EditTemplateState = EditTemplateState(
        initial = initial,
        accounts = accounts,
        expenseCategories = expenses,
        incomeCategories = incomes,
        categories = categories,
        message = message,
    )

    override fun onEvent(event: EditTemplateEvent) {
        when (event) {
            is EditTemplateEvent.Load -> viewModelScope.launch {
                load(event.templateId, event.fromTransactionId)
            }

            is EditTemplateEvent.Save -> viewModelScope.launch {
                message = save(event.template, event.isNew)
            }

            is EditTemplateEvent.Delete -> viewModelScope.launch { message = delete(event.template) }
            is EditTemplateEvent.Restore -> trash.restore(event.template) {
                message = EditTemplateMessage.Failed(event.template)
            }

            is EditTemplateEvent.MessageShown -> if (message == event.message) message = null
        }
    }

    private suspend fun load(templateId: UUID?, fromTransactionId: UUID?) {
        val newAccounts = accountOrder
            .sorted(accountRepository.findAll(), balances = null, newApp = false)
            .toImmutableList()
        val newExpenses = sortedCategories(TransactionType.EXPENSE).toImmutableList()
        val newIncomes = sortedCategories(TransactionType.INCOME).toImmutableList()
        val newCategories = sortedCategories(null).toImmutableList()
        val start = initial
            ?: templateId?.let { id -> templatesUseCase.findAll().find { it.entity.id == id }?.entity }
            ?: fromTransactionId?.let { copyOf(it) }
            ?: fresh(newAccounts, newExpenses)
        Snapshot.withMutableSnapshot {
            accounts = newAccounts
            expenses = newExpenses
            incomes = newIncomes
            categories = newCategories
            initial = start
        }
    }

    /** "Jadiin template": everything of the entry, without its tags and fee. */
    private suspend fun copyOf(id: UUID): TransactionTemplateEntity? = transactionDao.findById(id)?.let {
        TransactionTemplateEntity(
            title = it.title,
            type = it.type,
            amount = it.amount,
            accountId = it.accountId,
            toAccountId = it.toAccountId,
            toAmount = it.toAmount,
            categoryId = it.categoryId,
            description = it.description,
            id = UUID.randomUUID(),
        )
    }

    private fun fresh(accounts: List<Account>, expenses: List<Category>): TransactionTemplateEntity {
        val last = sharedPrefs.getString(SharedPrefs.LAST_SELECTED_ACCOUNT_ID, null)
        val account = accounts.find { it.id.value.toString() == last } ?: accounts.firstOrNull()
        return TransactionTemplateEntity(
            type = TransactionType.EXPENSE,
            amount = 0.0,
            accountId = account?.id?.value ?: NoAccount,
            categoryId = expenses.firstOrNull()?.id?.value,
            id = UUID.randomUUID(),
        )
    }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun save(template: TransactionTemplateEntity, isNew: Boolean): EditTemplateMessage = try {
        val saved = if (isNew) templatesUseCase.add(template) else update(template)
        if (saved) EditTemplateMessage.Saved else EditTemplateMessage.Exists
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Timber.e(e, "Cannot save a template")
        EditTemplateMessage.Failed(template)
    }

    /** Returns false when another one is exactly the same. */
    private suspend fun update(template: TransactionTemplateEntity): Boolean {
        val exists = templatesUseCase.findAll().map { it.entity }.any {
            it.id != template.id && it.copy(id = template.id, orderNum = template.orderNum) == template
        }
        if (!exists) templateWriter.save(template)
        return !exists
    }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun delete(template: TransactionTemplateEntity): EditTemplateMessage = try {
        trash.delete(template.id)
        EditTemplateMessage.Deleted(template)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Timber.e(e, "Cannot delete a template")
        EditTemplateMessage.DeleteFailed
    }
}
