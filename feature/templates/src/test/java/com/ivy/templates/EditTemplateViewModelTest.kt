package com.ivy.templates

import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.model.TransactionType
import com.ivy.data.DataObserver
import com.ivy.data.db.dao.fake.FakeTransactionTemplateDao
import com.ivy.data.db.dao.read.TransactionDao
import com.ivy.data.db.entity.TransactionEntity
import com.ivy.data.db.entity.TransactionTemplateEntity
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CategoryRepository
import com.ivy.domain.usecase.account.AccountOrder
import com.ivy.domain.usecase.template.TemplatesUseCase
import com.ivy.legacy.domain.action.category.SortedCategoriesAct
import com.ivy.ui.testing.runAsyncTest
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import java.util.UUID
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Test

class EditTemplateViewModelTest {
    private val cash = account("Tunai")
    private val goPay = account("GoPay")
    private val coffee = TransactionTemplateEntity(
        title = "Kopi",
        type = TransactionType.EXPENSE,
        amount = 18_000.0,
        accountId = goPay.id.value,
        orderNum = 0.0,
        id = UUID.randomUUID(),
    )
    private val dao = FakeTransactionTemplateDao()
    private val transactions = mockk<TransactionDao>()
    private lateinit var viewModel: EditTemplateViewModel

    @Before
    fun setup() {
        runBlocking { dao.save(coffee) }
        val accounts = mockk<AccountRepository> { coEvery { findAll() } returns listOf(cash, goPay) }
        val categories = mockk<CategoryRepository> { coEvery { findAll() } returns emptyList() }
        val order = mockk<AccountOrder> { every { sorted(any(), null, false) } returns listOf(cash, goPay) }
        val sorted = mockk<SortedCategoriesAct>()
        coEvery { sorted.invoke(any()) } returns emptyList()
        val prefs = mockk<SharedPrefs> {
            every { getString(SharedPrefs.LAST_SELECTED_ACCOUNT_ID, null) } returns goPay.id.value.toString()
        }
        viewModel = EditTemplateViewModel(
            templatesUseCase = TemplatesUseCase(dao, dao, accounts, categories),
            templateWriter = dao,
            transactionDao = transactions,
            accountRepository = accounts,
            accountOrder = order,
            sortedCategories = sorted,
            sharedPrefs = prefs,
            trash = TemplateTrash(CoroutineScope(Dispatchers.Unconfined), dao, DataObserver()),
        )
    }

    private fun loaded(
        templateId: UUID?,
        from: UUID? = null,
        test: suspend (state: () -> EditTemplateState) -> Unit,
    ) = viewModel.runAsyncTest { state ->
        viewModel.onEvent(EditTemplateEvent.Load(templateId, from))
        eventually(5.seconds) { state().initial.shouldNotBeNull() }
        test(state)
    }

    @Test
    fun `a new one starts with the account that was used last`() = loaded(templateId = null) { state ->
        with(state().initial!!) {
            accountId shouldBe goPay.id.value
            type shouldBe TransactionType.EXPENSE
            amount shouldBe 0.0
        }
    }

    @Test
    fun `from a transaction it takes what the entry says`() {
        val entry = TransactionEntity(
            id = UUID.randomUUID(),
            type = TransactionType.TRANSFER,
            amount = 50_000.0,
            accountId = goPay.id.value,
            toAccountId = cash.id.value,
            title = "Tarik",
            description = "ATM",
        )
        coEvery { transactions.findById(entry.id) } returns entry

        loaded(templateId = null, from = entry.id) { state ->
            with(state().initial!!) {
                title shouldBe "Tarik"
                description shouldBe "ATM"
                amount shouldBe 50_000.0
                toAccountId shouldBe cash.id.value
            }
        }
    }

    @Test
    fun `one that is exactly the same is not saved twice`() = loaded(templateId = null) { state ->
        viewModel.onEvent(EditTemplateEvent.Save(coffee.copy(id = UUID.randomUUID()), isNew = true))

        eventually(5.seconds) { state().message shouldBe EditTemplateMessage.Exists }
        dao.findAll().size shouldBe 1
    }

    @Test
    fun `an edit keeps the id`() = loaded(templateId = coffee.id) { state ->
        viewModel.onEvent(EditTemplateEvent.Save(coffee.copy(amount = 22_000.0), isNew = false))

        eventually(5.seconds) { state().message shouldBe EditTemplateMessage.Saved }
        dao.findAll().single() shouldBe coffee.copy(amount = 22_000.0)
    }

    @Test
    fun `an edit that becomes the same as another one is refused`() = loaded(templateId = coffee.id) { state ->
        val other = coffee.copy(id = UUID.randomUUID(), amount = 22_000.0, orderNum = 1.0)
        dao.save(other)

        viewModel.onEvent(EditTemplateEvent.Save(coffee.copy(amount = 22_000.0), isNew = false))

        eventually(5.seconds) { state().message shouldBe EditTemplateMessage.Exists }
        dao.findById(coffee.id) shouldBe coffee
    }

    @Test
    fun `a delete can be undone`() = loaded(templateId = coffee.id) { state ->
        viewModel.onEvent(EditTemplateEvent.Delete(coffee))

        eventually(5.seconds) { state().message shouldBe EditTemplateMessage.Deleted(coffee) }
        dao.findAll() shouldBe emptyList()

        viewModel.onEvent(EditTemplateEvent.Restore(coffee))

        eventually(5.seconds) { dao.findAll() shouldBe listOf(coffee) }
    }

    private fun account(name: String) = Account(
        id = AccountId(UUID.randomUUID()),
        name = NotBlankTrimmedString.unsafe(name),
        asset = AssetCode.unsafe("IDR"),
        color = ColorInt(1),
        icon = null,
        includeInBalance = true,
        orderNum = 0.0,
    )
}
