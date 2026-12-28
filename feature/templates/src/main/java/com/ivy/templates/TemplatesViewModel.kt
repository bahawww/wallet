package com.ivy.templates

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.ivy.base.di.AppCoroutineScope
import com.ivy.data.model.TransactionId
import com.ivy.data.DataObserver
import com.ivy.data.db.dao.write.WriteTransactionTemplateDao
import com.ivy.domain.usecase.template.RecordResult
import com.ivy.domain.usecase.template.RecordTemplateUseCase
import com.ivy.domain.usecase.template.Template
import com.ivy.domain.usecase.template.TemplatesUseCase
import com.ivy.ui.ComposeViewModel
import com.ivy.widget.balance.WalletBalanceWidgetReceiver
import com.ivy.base.legacy.refreshWidget
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import timber.log.Timber
import kotlin.coroutines.cancellation.CancellationException

@Stable
@HiltViewModel
class TemplatesViewModel @Inject constructor(
    private val templatesUseCase: TemplatesUseCase,
    private val recordTemplate: RecordTemplateUseCase,
    private val templateWriter: WriteTransactionTemplateDao,
    private val trash: TemplateTrash,
    private val dataObserver: DataObserver,
    @AppCoroutineScope
    private val appScope: CoroutineScope,
) : ComposeViewModel<TemplatesState, TemplatesEvent>() {
    private var templates by mutableStateOf<ImmutableList<Template>?>(null)
    private var message by mutableStateOf<TemplatesMessage?>(null)
    private var loadJob: Job? = null

    @Composable
    override fun uiState(): TemplatesState {
        LaunchedEffect(Unit) {
            load()
            dataObserver.writeEvents.collect { load() }
        }

        return TemplatesState(templates = templates, message = message)
    }

    override fun onEvent(event: TemplatesEvent) {
        when (event) {
            is TemplatesEvent.Record -> record(event.template)
            is TemplatesEvent.Undo -> undo(event.id)
            // A newer message can be there already
            is TemplatesEvent.MessageShown -> if (message == event.message) message = null
            is TemplatesEvent.Delete -> write {
                trash.delete(event.template.id)
                message = TemplatesMessage.Deleted(event.template)
            }

            is TemplatesEvent.Restore -> trash.restore(event.template) {
                message = TemplatesMessage.NotSaved
            }

            is TemplatesEvent.Move -> move(event.from, event.to)
        }
    }

    private fun record(template: Template) {
        viewModelScope.launch {
            when (val result = recordTemplate.record(template.entity.id)) {
                is RecordResult.Recorded -> {
                    message = TemplatesMessage.Recorded(template, result.id)
                    refreshWidget(WalletBalanceWidgetReceiver::class.java)
                }

                RecordResult.NeedsAmount -> message = TemplatesMessage.NeedsAmount(template)
                RecordResult.NotRecorded -> message = TemplatesMessage.NotRecorded(template)
                RecordResult.Ignored -> Unit
            }
        }
    }

    /** "Batalin" can come after the page is gone. */
    private fun undo(id: TransactionId) {
        appScope.launch {
            message = if (recordTemplate.undo(id)) {
                refreshWidget(WalletBalanceWidgetReceiver::class.java)
                TemplatesMessage.Undone
            } else {
                TemplatesMessage.UndoFailed
            }
        }
    }

    /** The list shows the new order at once. Only the rows that moved are written. */
    private fun move(from: Int, to: Int) {
        val old = templates ?: return
        if (from !in old.indices || to !in old.indices) return
        val moved = old.toMutableList()
            .apply { add(to, removeAt(from)) }
            .mapIndexed { index, template ->
                template.copy(entity = template.entity.copy(orderNum = index.toDouble()))
            }
        templates = moved.toImmutableList()
        val previous = old.map { it.entity }.toSet()
        write { templateWriter.saveMany(moved.map { it.entity }.filterNot { it in previous }) }
    }

    @Suppress("TooGenericExceptionCaught")
    private fun write(action: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Cannot write a template")
                message = TemplatesMessage.NotSaved
            }
            load()
        }
    }

    private fun load() {
        // A slower earlier load must not overwrite this one
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            templates = templatesUseCase.findAll().toImmutableList()
        }
    }
}
