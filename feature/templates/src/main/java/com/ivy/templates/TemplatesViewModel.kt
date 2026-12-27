package com.ivy.templates

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.lifecycle.viewModelScope
import com.ivy.base.legacy.refreshWidget
import com.ivy.data.db.dao.write.WriteTransactionTemplateDao
import com.ivy.data.model.Account as DomainAccount
import com.ivy.data.model.Category
import com.ivy.data.model.TransactionId
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CategoryRepository
import com.ivy.domain.usecase.template.RecordResult
import com.ivy.domain.usecase.template.RecordTemplateUseCase
import com.ivy.domain.usecase.template.Template
import com.ivy.domain.usecase.template.TemplatesUseCase
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.domain.deprecated.logic.AccountCreator
import com.ivy.ui.ComposeViewModel
import com.ivy.wallet.domain.action.settings.BaseCurrencyAct
import com.ivy.wallet.domain.deprecated.logic.CategoryCreator
import com.ivy.widget.balance.WalletBalanceWidgetReceiver
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Stable
@HiltViewModel
class TemplatesViewModel @Inject constructor(
    private val templatesUseCase: TemplatesUseCase,
    private val recordTemplate: RecordTemplateUseCase,
    private val templateWriter: WriteTransactionTemplateDao,
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val baseCurrencyAct: BaseCurrencyAct,
    private val accountCreator: AccountCreator,
    private val categoryCreator: CategoryCreator,
) : ComposeViewModel<TemplatesState, TemplatesEvent>() {
    private var templates by mutableStateOf<ImmutableList<TemplateItem>?>(null)
    private var accounts by mutableStateOf<ImmutableList<Account>>(persistentListOf())
    private var categories by mutableStateOf<ImmutableList<Category>>(persistentListOf())
    private var baseCurrency by mutableStateOf("")
    private var reordering by mutableStateOf(false)
    private var editing by mutableStateOf<TemplateEdit?>(null)
    private var message by mutableStateOf<TemplatesMessage?>(null)
    private var loadJob: Job? = null

    @Composable
    override fun uiState(): TemplatesState {
        LaunchedEffect(Unit) {
            load()
        }

        return TemplatesState(
            templates = templates,
            accounts = accounts,
            categories = categories,
            baseCurrency = baseCurrency,
            reordering = reordering,
            editing = editing,
            message = message,
        )
    }

    override fun onEvent(event: TemplatesEvent) {
        when (event) {
            is TemplatesEvent.Record -> record(event.template)
            is TemplatesEvent.Undo -> undo(event.id)
            // A newer message can be there already
            is TemplatesEvent.MessageShown -> if (message == event.message) message = null
            is TemplatesEvent.Edit -> editing = TemplateEdit(event.template)
            TemplatesEvent.Dismiss -> editing = null
            is TemplatesEvent.Save -> write { templateWriter.save(event.template) }
            is TemplatesEvent.Delete -> write { templateWriter.deleteById(event.id) }
            is TemplatesEvent.SetReordering -> reordering = event.reordering
            is TemplatesEvent.Reorder -> write {
                templateWriter.saveMany(event.templates.map { it.template.entity })
            }

            is TemplatesEvent.CreateAccount -> viewModelScope.launch {
                accountCreator.createAccount(event.data) { load() }
            }

            is TemplatesEvent.CreateCategory -> viewModelScope.launch {
                categoryCreator.createCategory(event.data) { load() }
            }

            is TemplatesEvent.EditCategory -> viewModelScope.launch {
                categoryCreator.editCategory(event.category) { load() }
            }
        }
    }

    private fun record(template: Template) {
        viewModelScope.launch {
            when (val result = recordTemplate.record(template.entity.id)) {
                is RecordResult.Recorded -> {
                    message = TemplatesMessage.Recorded(template, result.id)
                    refreshWidget(WalletBalanceWidgetReceiver::class.java)
                }

                RecordResult.NotRecorded, RecordResult.NeedsAmount -> message = TemplatesMessage.NotRecorded(template)
                RecordResult.Ignored -> Unit
            }
        }
    }

    private fun undo(id: TransactionId) {
        viewModelScope.launch {
            if (recordTemplate.undo(id)) {
                refreshWidget(WalletBalanceWidgetReceiver::class.java)
            } else {
                message = TemplatesMessage.UndoFailed
            }
        }
    }

    private fun write(action: suspend () -> Unit) {
        viewModelScope.launch {
            action()
            load()
        }
    }

    private fun load() {
        // A slower earlier load must not overwrite this one
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val newTemplates = templatesUseCase.findAll().map(::TemplateItem).toImmutableList()
            val newAccounts = accountRepository.findAll().map { it.toStripAccount() }
            val newCategories = categoryRepository.findAll()
            val newBaseCurrency = baseCurrencyAct(Unit)
            Snapshot.withMutableSnapshot {
                templates = newTemplates
                accounts = newAccounts.toImmutableList()
                categories = newCategories.toImmutableList()
                baseCurrency = newBaseCurrency
            }
        }
    }

    private fun DomainAccount.toStripAccount(): Account = Account(
        name = name.value,
        color = color.value,
        currency = asset.code,
        icon = icon?.id,
        orderNum = orderNum,
        includeInBalance = includeInBalance,
        id = id.value,
    )
}
