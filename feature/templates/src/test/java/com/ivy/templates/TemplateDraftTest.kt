package com.ivy.templates

import com.ivy.base.model.TransactionType
import com.ivy.data.db.entity.TransactionTemplateEntity
import com.ivy.legacy.datamodel.Account
import io.kotest.matchers.shouldBe
import java.util.UUID
import org.junit.Test

class TemplateDraftTest {
    private val bank = Account(name = "Bank", color = 0, currency = "IDR")
    private val cash = Account(name = "Cash", color = 0, currency = "IDR")
    private val wise = Account(name = "Wise", color = 0, currency = "USD")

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
        transfer.isValid shouldBe true
        draft(from = bank, to = wise, toAmount = null).isValid shouldBe false
        draft(from = bank, to = cash, toAmount = null).isValid shouldBe true
    }

    @Test
    fun `a transfer needs two accounts`() {
        draft(from = bank, to = bank, toAmount = null).isValid shouldBe false
        draft(from = bank, to = null, toAmount = null).isValid shouldBe false
        draft(from = null, to = bank, toAmount = null).isValid shouldBe false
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
            accountId = from?.id ?: UUID.randomUUID(),
            toAccountId = to?.id,
            toAmount = toAmount,
            id = UUID.randomUUID(),
        ),
        account = from,
        toAccount = to,
        category = null,
    )
}
