package com.ivy.categories

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.ivy.base.di.AppCoroutineScope
import com.ivy.base.model.TransactionType
import com.ivy.data.db.dao.read.TransactionDao
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.primitive.IconAsset
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.repository.CategoryRepository
import com.ivy.design.l0_system.Green // kit-ok: the saved color of 2.0
import com.ivy.domain.usecase.category.CategoryTypesUseCase
import com.ivy.ui.ComposeViewModel
import com.ivy.wallet.domain.deprecated.logic.CategoryCreator
import com.ivy.wallet.domain.deprecated.logic.model.CreateCategoryData
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
import javax.inject.Inject
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
internal class EditCategoryViewModel @Inject constructor(
    private val categoryRepository: CategoryRepository,
    private val categoryCreator: CategoryCreator,
    private val categoryTypes: CategoryTypesUseCase,
    private val transactionDao: TransactionDao,
    private val memory: CategoriesMemory,
    @AppCoroutineScope
    private val appScope: CoroutineScope,
) : ComposeViewModel<EditCategoryState, EditCategoryEvent>() {
    private var state by mutableStateOf(
        EditCategoryState(
            isLoading = true,
            stored = null,
            storedType = TransactionType.EXPENSE,
            others = persistentListOf(),
            transactions = 0,
            done = null,
            failed = null,
        )
    )
    private var isStarted = false
    private var isWorking = false

    @Composable
    override fun uiState(): EditCategoryState = state

    override fun onEvent(event: EditCategoryEvent) {
        when (event) {
            is EditCategoryEvent.Start -> start(event.categoryId, event.type)
            is EditCategoryEvent.Save -> work(event) { save(event) }
            EditCategoryEvent.Delete -> work(event) { delete() }
            EditCategoryEvent.ExistsShown -> state = state.copy(done = null)
            EditCategoryEvent.FailureShown -> state = state.copy(failed = null)
        }
    }

    /** Puts a deleted category back, also when its page is gone. */
    fun restore(category: Category) {
        appScope.launch { categoryRepository.save(category) }
    }

    private fun start(categoryId: UUID?, type: TransactionType) {
        if (isStarted) return
        isStarted = true
        viewModelScope.launch {
            state = withContext(Dispatchers.Default) { load(categoryId, type) }
        }
    }

    /** One save or delete at a time: a second tap must not make a second category. */
    private fun work(event: EditCategoryEvent, block: suspend () -> EditCategoryDone?) {
        if (isWorking || state.done != null) return
        isWorking = true
        viewModelScope.launch {
            val done = runCatching { withContext(Dispatchers.Default) { block() } }.getOrNull()
            state = if (done == null) state.copy(failed = event) else state.copy(done = done)
            isWorking = false
        }
    }

    private suspend fun load(categoryId: UUID?, type: TransactionType): EditCategoryState {
        val categories = categoryRepository.findAll()
        val types = categoryTypes()
        val stored = categories.firstOrNull { it.id.value == categoryId }
        val counts = transactionDao.typeCounts().firstOrNull { it.categoryId == categoryId }
        return state.copy(
            isLoading = false,
            stored = stored,
            storedType = stored?.let { types[it.id] } ?: type,
            others = categories.filter { it.id.value != categoryId }
                .map { OtherCategory(it.id, it.name.value, types[it.id] ?: TransactionType.EXPENSE) }
                .toImmutableList(),
            transactions = counts?.run { income + expense } ?: 0,
        )
    }

    /** Null = nothing was saved. */
    private suspend fun save(event: EditCategoryEvent.Save): EditCategoryDone? {
        val name = event.name.trim()
        val same = state.others.firstOrNull {
            it.type == event.type && it.name.trim().equals(name, ignoreCase = true)
        }
        if (same != null) return EditCategoryDone.Exists(same.id, same.name)
        val stored = state.stored
        val saved = if (stored == null) {
            create(name, event)
        } else {
            edit(stored, name, event)
        }
        return saved?.let {
            memory.saved(event.type)
            EditCategoryDone.Saved(it.id)
        }
    }

    private suspend fun create(name: String, event: EditCategoryEvent.Save): Category? =
        categoryCreator.createCategory(
            CreateCategoryData(name = name, color = Green, icon = event.icon, type = event.type)
        )

    private suspend fun edit(stored: Category, name: String, event: EditCategoryEvent.Save): Category? {
        val icon = event.icon?.let(IconAsset::from)?.getOrNull() ?: stored.icon
        return NotBlankTrimmedString.from(name).getOrNull()?.let {
            categoryCreator.editCategory(stored.copy(name = it, icon = icon, type = event.type))
        }
    }

    private suspend fun delete(): EditCategoryDone? = state.stored?.let {
        categoryRepository.deleteById(CategoryId(it.id.value))
        EditCategoryDone.Deleted(it)
    }
}
