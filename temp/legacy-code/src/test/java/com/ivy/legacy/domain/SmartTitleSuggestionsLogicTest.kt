package com.ivy.legacy.domain

import com.ivy.base.model.TransactionType
import com.ivy.data.db.dao.fake.FakeTransactionDao
import com.ivy.data.db.entity.TransactionEntity
import com.ivy.data.model.TransactionId
import com.ivy.data.model.feeId
import com.ivy.wallet.domain.deprecated.logic.SmartTitleSuggestionsLogic
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.Instant
import java.util.UUID

class SmartTitleSuggestionsLogicTest {
    @Test
    fun `the title of a fee is not suggested for a new entry`() = runTest {
        val dao = FakeTransactionDao()
        val account = UUID.randomUUID()
        val category = UUID.randomUUID()
        val rent = TransactionEntity(
            accountId = account,
            type = TransactionType.EXPENSE,
            amount = 500_000.0,
            title = "Rent",
            dateTime = Instant.EPOCH,
            categoryId = category,
        )
        dao.save(rent)
        dao.save(rent.copy(id = TransactionId(rent.id).feeId().value, title = "Rent fee"))
        val suggestions = SmartTitleSuggestionsLogic(dao)

        suggestions.suggest(null, category, null) shouldBe setOf("Rent")
        suggestions.suggest(null, null, account) shouldBe setOf("Rent")
    }
}
