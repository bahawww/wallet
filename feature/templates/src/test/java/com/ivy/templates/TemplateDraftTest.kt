package com.ivy.templates

import com.ivy.base.model.TransactionType
import com.ivy.data.db.entity.TransactionTemplateEntity
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.NotBlankTrimmedString
import io.kotest.matchers.shouldBe
import java.util.UUID
import org.junit.Test

class TemplateDraftTest {
    private val bank = account("Bank", "IDR")
    private val cash = account("Cash", "IDR")
    private val wise = account("Wise", "USD")

    private val transfer = draft(from = bank, to = wise, toAmount = 6.0)

    @Test
    fun `a new amount keeps the rate`() {
        with(transfer.withAmount(200_000.0)) {
            amount shouldBe 200_000.0
            toAmount shouldBe 12.0
        }
    }

    @Test
    fun `another account keeps the amount that arrives only in the same currency`() {
        transfer.withAccount(cash).toAmount shouldBe 6.0
        transfer.withAccount(wise).toAmount shouldBe null
        transfer.withToAccount(cash).toAmount shouldBe null
    }

    @Test
    fun `a transfer to another currency needs the amount that arrives`() {
        transfer.missing() shouldBe null
        draft(from = bank, to = wise, toAmount = null).missing() shouldBe TemplateMissing.Received
        draft(from = bank, to = cash, toAmount = null).missing() shouldBe null
    }

    @Test
    fun `without an amount nothing that arrives is asked for`() {
        val draft = draft(from = bank, to = wise, toAmount = null)

        draft.copy(entity = draft.entity.copy(amount = 0.0)).missing() shouldBe null
    }

    @Test
    fun `what is missing is asked for in the order of the form`() {
        draft(from = null, to = null, toAmount = null).missing() shouldBe TemplateMissing.Account
        draft(from = bank, to = null, toAmount = null).missing() shouldBe TemplateMissing.ToAccount
        draft(from = bank, to = bank, toAmount = null).missing() shouldBe TemplateMissing.ToAccount
    }

    @Test
    fun `the account of the other side swaps them`() {
        val draft = draft(from = bank, to = cash, toAmount = null)

        with(draft.withAccount(cash)) {
            accountId shouldBe cash.id.value
            toAccountId shouldBe bank.id.value
        }
        with(draft.withToAccount(bank)) {
            accountId shouldBe cash.id.value
            toAccountId shouldBe bank.id.value
        }
    }

    @Test
    fun `the amount that arrives has the decimals of its currency`() {
        transfer.withAmount(100_100.0).toAmount shouldBe 6.01
    }

    @Test
    fun `an empty name and an unused amount are not stored`() {
        val draft = draft(from = bank, to = cash, toAmount = 6.0)

        with(draft.copy(entity = draft.entity.copy(title = "  ")).cleaned()) {
            title shouldBe null
            toAmount shouldBe null
        }
    }

    private fun draft(from: Account?, to: Account?, toAmount: Double?) = TemplateDraft(
        entity = TransactionTemplateEntity(
            title = "Top up",
            type = TransactionType.TRANSFER,
            amount = 100_000.0,
            accountId = from?.id?.value ?: UUID.randomUUID(),
            toAccountId = to?.id?.value,
            toAmount = toAmount,
            id = UUID.randomUUID(),
        ),
        account = from,
        toAccount = to,
        category = null,
    )

    private fun account(name: String, currency: String) = Account(
        id = AccountId(UUID.randomUUID()),
        name = NotBlankTrimmedString.unsafe(name),
        asset = AssetCode.unsafe(currency),
        color = ColorInt(0),
        icon = null,
        includeInBalance = true,
        orderNum = 0.0,
    )
}
