package com.ivy.widget.templates

import com.ivy.base.model.TransactionType
import com.ivy.data.db.entity.TransactionTemplateEntity
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.domain.usecase.template.Template
import io.kotest.matchers.shouldBe
import org.junit.Test
import java.util.Locale
import java.util.UUID

class TemplateRowTest {
    init {
        Locale.setDefault(Locale.US)
    }

    private val bank = account("Bank", "IDR")
    private val template = Template(
        entity = TransactionTemplateEntity(
            type = TransactionType.TRANSFER,
            amount = 100_000.0,
            accountId = bank.id.value,
            toAmount = 6.0,
            id = UUID.randomUUID(),
        ),
        account = bank,
        toAccount = account("Wise", "USD"),
        category = null,
    )

    @Test
    fun `a row shows both amounts of a transfer between currencies`() {
        detail(hideAmount = false) shouldBe "100,000.00 IDR → 6.00 USD · Bank → Wise"
    }

    @Test
    fun `a hidden amount is not stored in the widget`() {
        detail(hideAmount = true) shouldBe "Bank → Wise"
    }

    @Test
    fun `income has a plus, because a category hides its icon`() {
        val salary = template.copy(
            entity = template.entity.copy(type = TransactionType.INCOME, toAmount = null),
            toAccount = null
        )
        templateRow(salary, "Salary", hideAmount = false).detail shouldBe
                "+100,000.00 IDR · Bank"
    }

    private fun detail(hideAmount: Boolean) = templateRow(template, "Top up", hideAmount).detail

    private fun account(name: String, currency: String) = Account(
        id = AccountId(UUID.randomUUID()),
        name = NotBlankTrimmedString.unsafe(name),
        asset = AssetCode.unsafe(currency),
        color = ColorInt(1),
        icon = null,
        includeInBalance = true,
        orderNum = 0.0,
    )

    @Test
    fun `counts how many times in a row a template was recorded`() {
        val coffee = null.andNow("coffee")
        coffee shouldBe RecordedTemplate("coffee", times = 1)
        coffee.andNow("coffee") shouldBe RecordedTemplate("coffee", times = 2)
        coffee.andNow("lunch") shouldBe RecordedTemplate("lunch", times = 1)
    }
}
