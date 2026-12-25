package com.ivy.legacy.ui.component.transaction

import com.ivy.base.legacy.Transaction
import com.ivy.base.legacy.TransactionHistoryItem
import com.ivy.base.model.TransactionType
import io.kotest.matchers.shouldBe
import java.math.BigDecimal
import java.util.UUID
import org.junit.Test

class HistoryRowTest {
    @Test
    fun `transactions are counted per day`() {
        val history = listOf(divider(), transaction(), transaction(), divider(), transaction())

        val places = history.withPlaceInDay(withTransfers = false).map { it.index to it.count }

        // The count of a date is how many transactions its total is made of
        places shouldBe listOf(0 to 2, 0 to 2, 1 to 2, 0 to 1, 0 to 1)
    }

    @Test
    fun `a transfer is part of the total of a day only in an account`() {
        val history = listOf(divider(), transaction(), transaction(TransactionType.TRANSFER))

        history.withPlaceInDay(withTransfers = false).first().count shouldBe 1
        history.withPlaceInDay(withTransfers = true).first().count shouldBe 2
    }

    @Test
    fun `every item stays in its order`() {
        val history = listOf(transaction(), divider(), divider(), transaction(), transaction())

        history.withPlaceInDay(withTransfers = false).map { it.item } shouldBe history
    }

    @Test
    fun `a repeated item gets its own key`() {
        val keys = ItemKeys()

        listOf("a", "b", "a", "a").map(keys::unique) shouldBe listOf("a", "b", "a#1", "a#2")
    }

    private fun divider() = object : TransactionHistoryItem {}

    private fun transaction(type: TransactionType = TransactionType.EXPENSE) = Transaction(
        accountId = UUID.randomUUID(),
        type = type,
        amount = BigDecimal.ONE
    )
}
