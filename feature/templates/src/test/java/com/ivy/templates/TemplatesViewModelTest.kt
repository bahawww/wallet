package com.ivy.templates

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import com.ivy.data.DataObserver
import com.ivy.base.legacy.refreshWidget
import com.ivy.base.model.TransactionType
import com.ivy.data.db.dao.fake.FakeTransactionTemplateDao
import com.ivy.data.db.entity.TransactionTemplateEntity
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.TransactionId
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CategoryRepository
import com.ivy.domain.usecase.template.RecordResult
import com.ivy.domain.usecase.template.RecordTemplateUseCase
import com.ivy.domain.usecase.template.TemplatesUseCase
import com.ivy.ui.testing.runAsyncTest
import com.ivy.widget.balance.WalletBalanceWidgetReceiver
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import io.mockk.verify
import java.util.UUID
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test

class TemplatesViewModelTest {
    private val goPay = Account(
        id = AccountId(UUID.randomUUID()),
        name = NotBlankTrimmedString.unsafe("GoPay"),
        asset = AssetCode.unsafe("IDR"),
        color = ColorInt(1),
        icon = null,
        includeInBalance = true,
        orderNum = 0.0,
    )
    private val coffee = template("Kopi", orderNum = 0.0)
    private val parking = template("Parkir", orderNum = 1.0)
    private val entryId = TransactionId(UUID.randomUUID())
    private val dao = FakeTransactionTemplateDao()
    private val recordTemplate = mockk<RecordTemplateUseCase>()
    private val observer = DataObserver()
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private lateinit var viewModel: TemplatesViewModel

    @Before
    fun setup() {
        mockkStatic("com.ivy.base.legacy.GlobalUtilsKt")
        every { refreshWidget(any()) } returns Unit
        runBlocking { dao.saveMany(listOf(coffee, parking)) }
        val accounts = mockk<AccountRepository> { coEvery { findAll() } returns listOf(goPay) }
        val categories = mockk<CategoryRepository> { coEvery { findAll() } returns emptyList() }
        coEvery { recordTemplate.record(any()) } returns RecordResult.Recorded(entryId)
        coEvery { recordTemplate.undo(any()) } returns true
        viewModel = TemplatesViewModel(
            templatesUseCase = TemplatesUseCase(dao, dao, accounts, categories),
            recordTemplate = recordTemplate,
            templateWriter = dao,
            trash = TemplateTrash(scope, dao, observer),
            dataObserver = observer,
            appScope = scope,
        )
    }

    @After
    fun tearDown() = unmockkAll()

    private fun runLoadedTest(test: suspend (state: () -> TemplatesState) -> Unit) =
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().names() shouldBe listOf("Kopi", "Parkir") }
            test(state)
        }

    @Test
    fun `a tap records the template and undo removes that entry`() = runLoadedTest { state ->
        val template = state().templates!!.first()

        viewModel.onEvent(TemplatesEvent.Record(template))

        val message = TemplatesMessage.Recorded(template, entryId)
        eventually(5.seconds) { state().message shouldBe message }
        coVerify(exactly = 1) { recordTemplate.record(coffee.id) }

        viewModel.onEvent(TemplatesEvent.MessageShown(message))
        viewModel.onEvent(TemplatesEvent.Undo(entryId))

        eventually(5.seconds) {
            state().message shouldBe TemplatesMessage.Undone
            coVerify(exactly = 1) { recordTemplate.undo(entryId) }
            verify(exactly = 2) { refreshWidget(WalletBalanceWidgetReceiver::class.java) }
        }
    }

    @Test
    fun `an entry that was not recorded or removed is reported`() = runLoadedTest { state ->
        val template = state().templates!!.first()
        coEvery { recordTemplate.record(any()) } returns RecordResult.NotRecorded
        coEvery { recordTemplate.undo(any()) } returns false

        viewModel.onEvent(TemplatesEvent.Record(template))
        eventually(5.seconds) { state().message shouldBe TemplatesMessage.NotRecorded(template) }

        viewModel.onEvent(TemplatesEvent.Undo(entryId))
        eventually(5.seconds) { state().message shouldBe TemplatesMessage.UndoFailed }
    }

    @Test
    fun `the end of an older message keeps the newer one`() = runLoadedTest { state ->
        val (first, second) = state().templates!!
        viewModel.onEvent(TemplatesEvent.Record(second))
        val newer = TemplatesMessage.Recorded(second, entryId)
        eventually(5.seconds) { state().message shouldBe newer }

        viewModel.onEvent(TemplatesEvent.MessageShown(TemplatesMessage.Recorded(first, entryId)))

        state().message shouldBe newer
    }

    @Test
    fun `a template without an amount asks for the form`() = runLoadedTest { state ->
        val template = state().templates!!.first()
        coEvery { recordTemplate.record(any()) } returns RecordResult.NeedsAmount

        viewModel.onEvent(TemplatesEvent.Record(template))

        eventually(5.seconds) { state().message shouldBe TemplatesMessage.NeedsAmount(template) }
    }

    @Test
    fun `a deleted template leaves the list and undo brings back the same row`() = runLoadedTest { state ->
        viewModel.onEvent(TemplatesEvent.Delete(coffee))

        eventually(5.seconds) {
            state().names() shouldBe listOf("Parkir")
            state().message shouldBe TemplatesMessage.Deleted(coffee)
        }

        viewModel.onEvent(TemplatesEvent.Restore(coffee))

        eventually(5.seconds) { state().names() shouldBe listOf("Kopi", "Parkir") }
        dao.findById(coffee.id) shouldBe coffee
    }

    @Test
    fun `a move is stored`() = runLoadedTest { state ->
        viewModel.onEvent(TemplatesEvent.Move(from = 1, to = 0))

        eventually(5.seconds) {
            state().names() shouldBe listOf("Parkir", "Kopi")
            dao.findAll().map { it.title } shouldBe listOf("Parkir", "Kopi")
        }
    }

    private fun TemplatesState.names() = templates?.map { it.name }

    private fun template(title: String, orderNum: Double) = TransactionTemplateEntity(
        title = title,
        type = TransactionType.EXPENSE,
        amount = 18_000.0,
        accountId = goPay.id.value,
        orderNum = orderNum,
        id = UUID.randomUUID(),
    )
}
