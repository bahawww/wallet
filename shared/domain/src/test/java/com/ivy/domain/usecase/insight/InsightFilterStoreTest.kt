package com.ivy.domain.usecase.insight

import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.domain.money.InsightFilter
import com.ivy.domain.usecase.WalletWorld
import com.ivy.domain.usecase.account
import com.ivy.domain.usecase.template.categoryRepository
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.util.UUID

class InsightFilterStoreTest {
    private val world = WalletWorld()
    private val observer = DataObserver()
    private val bca = account("BCA", "IDR")

    @Test
    fun `deleted ids leave the filter, without a category stays`() = runTest {
        world.add(bca)
        val store = InsightFilterStore(
            accountRepository = world.accountRepository,
            categoryRepository = categoryRepository(),
            dataObserver = observer,
            scope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher()),
        )
        store.set(
            InsightFilter(
                categories = setOf(null, UUID.randomUUID()),
                accounts = setOf(bca.id.value, UUID.randomUUID()),
            )
        )

        observer.post(DataWriteEvent.AllDataChange)

        store.filter.value shouldBe
            InsightFilter(categories = setOf(null), accounts = setOf(bca.id.value))
    }
}
