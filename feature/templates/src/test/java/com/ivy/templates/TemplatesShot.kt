package com.ivy.templates

import androidx.compose.runtime.Composable
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.base.model.TransactionType
import com.ivy.data.db.entity.TransactionTemplateEntity
import com.ivy.data.model.Account
import com.ivy.data.model.primitive.AssetCode
import com.ivy.domain.usecase.template.Template
import com.ivy.ui.kit.frame.KitTab
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.testing.kit.KitFixtureDomain
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitOpen
import com.ivy.ui.testing.kit.KitShot
import com.ivy.ui.testing.kit.floatingOn
import kotlinx.collections.immutable.toImmutableList
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/** The pictures `template-*` of docs/wallet-3/gambar. */
@RunWith(TestParameterInjector::class)
class TemplatesShot : KitShot() {
    private val accounts = KitFixtureDomain.accounts()
    private val categories = KitFixtureDomain.categories().toImmutableList()
    private val stored = KitFixtureDomain.templates()
    private val gopay = KitFixtureDomain.accountId("gopay")
    private val dollars = accounts.map { if (it.id.value == gopay) it.copy(asset = AssetCode.unsafe("USD")) else it }

    private fun templates(
        entities: List<TransactionTemplateEntity> = stored,
        from: List<Account> = accounts,
    ): TemplatesState = TemplatesState(
        templates = entities.map { entity ->
            Template(
                entity = entity,
                account = from.find { it.id.value == entity.accountId },
                toAccount = from.find { it.id.value == entity.toAccountId },
                category = categories.find { it.id.value == entity.categoryId },
            )
        }.toImmutableList(),
        message = null,
    )

    private val cases = templates(
        entities = stored.map {
            when (it.title) {
                "Gojek" -> it.copy(amount = 0.0)
                "Kopi Kenangan" -> it.copy(accountId = UUID.randomUUID())
                "Isi saldo GoPay" -> it.copy(amount = 100_000.0, toAmount = 6.0)
                else -> it
            }
        },
        from = dollars,
    )

    private fun list(
        picture: String,
        frame: KitFrame,
        state: TemplatesState = templates(),
        open: KitOpen = KitOpen(),
        sheet: @Composable () -> Unit = {},
    ): Unit = shot(picture = picture, frame = frame, floating = floatingOn(KitTab.More), open = open) {
        TemplatesPage(state = state, onEvent = {}, onBack = {}, onOpen = {})
        sheet()
    }

    private fun form(
        picture: String,
        frame: KitFrame,
        entity: TransactionTemplateEntity,
        isNew: Boolean,
        from: List<Account> = accounts,
    ): Unit = shot(picture = picture, frame = frame) {
        EditTemplatePage(
            state = EditTemplateState(
                initial = entity,
                accounts = from.toImmutableList(),
                expenseCategories = categories,
                incomeCategories = categories,
                categories = categories,
                message = null,
            ),
            isNew = isNew,
            picked = null,
            onPick = {},
            onEvent = {},
            onBack = {},
            onOpen = {},
        )
    }

    private val blank = TransactionTemplateEntity(
        type = TransactionType.EXPENSE,
        amount = 0.0,
        accountId = gopay,
        categoryId = KitFixtureDomain.categoryId("makan"),
        id = UUID.randomUUID(),
    )

    @Test
    fun template(@TestParameter("L", "K") frame: KitFrame): Unit = list("template", frame)

    @Test
    fun recorded(): Unit = list(
        picture = "template",
        frame = KitFrame.D,
        open = KitOpen(toast = KitToast("Warung Bu Sri dicatat", "Batalin")),
    )

    @Test
    fun empty(): Unit = list("template-kosong", KitFrame.L, templates(emptyList()))

    @Test
    fun held(): Unit = list("template-tahan", KitFrame.L, open = KitOpen(held = "Gojek"))

    @Test
    fun hidden(): Unit = list("template-hide", KitFrame.L, open = KitOpen(hidesAmounts = true))

    @Test
    fun cases(): Unit = list("template-kasus", KitFrame.L, cases)

    @Test
    fun sorting() {
        val state = templates()
        list("template-urut", KitFrame.L, state) {
            SortTemplates(requireNotNull(state.templates), {}, {})
        }
    }

    @Test
    fun new(): Unit = form("template-baru", KitFrame.L, blank, isNew = true)

    @Test
    fun edit(@TestParameter("D", "K") frame: KitFrame): Unit =
        form("template-baru", frame, stored.first(), isNew = false)

    @Test
    fun transfer(): Unit = form(
        picture = "template-baru-transfer",
        frame = KitFrame.L,
        entity = blank.copy(
            type = TransactionType.TRANSFER,
            amount = 100_000.0,
            accountId = KitFixtureDomain.accountId("bca"),
            toAccountId = gopay,
            toAmount = 6.0,
            categoryId = null,
        ),
        isNew = true,
        from = dollars,
    )
}
