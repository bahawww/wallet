package com.ivy.domain.usecase.template

import androidx.compose.runtime.Immutable
import com.ivy.data.db.dao.read.TransactionTemplateDao
import com.ivy.data.db.dao.write.WriteTransactionTemplateDao
import com.ivy.data.db.entity.TransactionTemplateEntity
import com.ivy.data.model.Account
import com.ivy.data.model.Category
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CategoryRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/** A template with what it points to. An account or a category that was deleted since is null. */
@Immutable
data class Template(
    val entity: TransactionTemplateEntity,
    val account: Account?,
    val toAccount: Account?,
    val category: Category?,
) {
    /** Null when only the type is left to name it. */
    val name: String?
        get() = entity.title?.takeIf { it.isNotBlank() } ?: category?.name?.value
}

@Singleton
class TemplatesUseCase @Inject constructor(
    private val templateDao: TransactionTemplateDao,
    private val templateWriter: WriteTransactionTemplateDao,
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
) {
    private val mutex = Mutex()

    suspend fun findAll(): List<Template> {
        val templates = templateDao.findAll()
        val accounts = accountRepository.findAll().associateBy { it.id.value }
        val categories = categoryRepository.findAll().associateBy { it.id.value }
        return templates.map {
            Template(
                entity = it,
                account = accounts[it.accountId],
                toAccount = accounts[it.toAccountId],
                category = categories[it.categoryId],
            )
        }
    }

    /** Adds the [template] to the end. Returns false when the same one is already there. */
    suspend fun add(template: TransactionTemplateEntity): Boolean = mutex.withLock {
        val templates = templateDao.findAll()
        val exists = templates.any {
            it.copy(id = template.id, orderNum = template.orderNum) == template
        }
        if (!exists) {
            val last = templates.maxOfOrNull { it.orderNum } ?: -1.0
            templateWriter.save(template.copy(orderNum = last + 1))
        }
        !exists
    }
}
