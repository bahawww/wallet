package com.ivy.domain.usecase.insight

import com.ivy.base.di.AppCoroutineScope
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CategoryRepository
import com.ivy.domain.money.InsightFilter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/** The filter that Kategori and Tren share. In memory only. */
@Singleton
class InsightFilterStore @Inject constructor(
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    dataObserver: DataObserver,
    @AppCoroutineScope scope: CoroutineScope,
) {
    private val state = MutableStateFlow(InsightFilter())
    val filter: StateFlow<InsightFilter> = state.asStateFlow()

    init {
        scope.launch {
            dataObserver.writeEvents.collect {
                if (it is DataWriteEvent.AccountChange || it is DataWriteEvent.CategoryChange) {
                    dropDeleted()
                }
            }
        }
    }

    fun set(filter: InsightFilter) {
        state.value = filter
    }

    private suspend fun dropDeleted() {
        if (state.value == InsightFilter()) return
        val accounts = accountRepository.findAll().map { it.id.value }.toSet()
        val categories = categoryRepository.findAll().map { it.id.value }.toSet()
        state.update { old ->
            InsightFilter(
                categories = old.categories.filter { it == null || it in categories }.toSet(),
                accounts = old.accounts.filter { it in accounts }.toSet(),
            )
        }
    }
}
