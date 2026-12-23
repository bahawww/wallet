package com.ivy.data.repository

import com.ivy.data.DataWriteEvent
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.repository.fake.fakeRepositoryMemoFactory
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.util.UUID

class RepositoryMemoTest {
    private val memo = fakeRepositoryMemoFactory().createMemo(
        getDataWriteSaveEvent = DataWriteEvent::SaveAccounts,
        getDateWriteDeleteEvent = DataWriteEvent::DeleteAccounts,
    )
    private val old = Account(
        id = AccountId(UUID.randomUUID()),
        name = NotBlankTrimmedString.unsafe("Old"),
        asset = AssetCode.USD,
        color = ColorInt(0),
        icon = null,
        includeInBalance = true,
        orderNum = 0.0,
    )

    @Test
    fun `a slow read doesn't bring back data older than a concurrent save`() = runTest {
        val new = old.copy(name = NotBlankTrimmedString.unsafe("New"))
        val dbRead = CompletableDeferred<List<Account>>()

        val read = launch { memo.findAll({ dbRead.await() }) { toList() } }
        testScheduler.runCurrent()
        val save = launch { memo.save(new) {} }
        testScheduler.runCurrent()
        dbRead.complete(listOf(old))
        read.join()
        save.join()

        memo.findAll({ error("must be memoized") }) { toList() } shouldBe listOf(new)
    }

    @Test
    fun `saving while the memo is being read doesn't crash the reader`() = runTest {
        memo.findAll({ listOf(old) }) { toList() }

        val read = memo.findAll({ error("must be memoized") }) {
            val items = iterator()
            launch { memo.save(old.copy(id = AccountId(UUID.randomUUID()))) {} }
            testScheduler.runCurrent()
            items.asSequence().toList()
        }

        read shouldBe listOf(old)
    }

    @Test
    fun `the first read has the same order as the next ones`() = runTest {
        val first = old.copy(id = AccountId(UUID.randomUUID()), orderNum = -1.0)

        val read = memo.findAll({ listOf(old, first) }) { sortedBy { it.orderNum } }

        read shouldBe memo.findAll({ error("must be memoized") }) { sortedBy { it.orderNum } }
    }
}
