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
import java.util.Locale
import java.util.UUID
import org.junit.Test

class TemplateRowTest {
    private val bank = account("Bank", "IDR")
    private val template = Template(
        entity = TransactionTemplateEntity(
            type = TransactionType.TRANSFER,
            amount = 100_000.0,
            accountId = bank.id.value,
            toAccountId = UUID.randomUUID(),
            toAmount = 6.0,
            id = UUID.randomUUID(),
        ),
        account = bank,
        toAccount = account("Wise", "USD"),
        category = null,
    )

    private val words = RowWords(
        locale = Locale.forLanguageTag("id-ID"),
        baseCurrency = "IDR",
        deletedAccount = "Akun dihapus",
        route = "%1\$s ke %2\$s",
    )

    @Test
    fun `a transfer between currencies shows only the money that leaves, without a sign`() {
        val row = row(template)

        row.amount shouldBe "100.000"
        row.accounts shouldBe "Bank ke Wise"
    }

    @Test
    fun `a hidden amount is not stored in the widget`() {
        val row = templateRow(template, "Top up", hideAmount = true, words = words)

        row.amount shouldBe ""
        row.accounts shouldBe "Bank ke Wise"
    }

    @Test
    fun `an expense has a minus, an income a plus`() {
        row(entry(TransactionType.EXPENSE, 28_000.0)).amount shouldBe "\u221228.000"
        row(entry(TransactionType.INCOME, 28_000.0)).amount shouldBe "+28.000"
        row(entry(TransactionType.EXPENSE, 28_000.0)).accounts shouldBe "Bank"
    }

    @Test
    fun `another currency has its code after the sign`() {
        val usd = entry(TransactionType.EXPENSE, 5.0).copy(account = account("Wise", "USD"))

        row(usd).amount shouldBe "\u2212USD 5,00"
    }

    @Test
    fun `no amount is blank`() {
        row(entry(TransactionType.EXPENSE, 0.0)).amount shouldBe ""
    }

    @Test
    fun `a deleted account is named so`() {
        row(template.copy(account = null)).accounts shouldBe "Akun dihapus ke Wise"
    }

    private fun row(template: Template) =
        templateRow(template, "Top up", hideAmount = false, words = words)

    private fun entry(type: TransactionType, amount: Double) = template.copy(
        entity = template.entity.copy(
            type = type,
            amount = amount,
            toAccountId = null,
            toAmount = null,
        ),
        toAccount = null,
    )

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
