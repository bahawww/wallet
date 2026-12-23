package com.ivy.search

import com.ivy.base.legacy.TransactionHistoryItem
import com.ivy.data.repository.CategoryRepository
import com.ivy.ui.testing.runAsyncTest
import com.ivy.wallet.domain.action.account.AccountsAct
import com.ivy.wallet.domain.action.settings.BaseCurrencyAct
import com.ivy.wallet.domain.action.transaction.AllTrnsAct
import com.ivy.wallet.domain.action.transaction.TrnsWithDateDivsAct
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.mockk
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.seconds
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.delay
import org.junit.Test

class SearchViewModelTest {
    @Test
    fun `a slow result of an old query does not replace the newest one`() {
        val old = mockk<TransactionHistoryItem>()
        val newest = mockk<TransactionHistoryItem>()
        val calls = AtomicInteger()
        val accountsAct = mockk<AccountsAct>()
        coEvery { accountsAct(Unit) } returns persistentListOf()
        val baseCurrencyAct = mockk<BaseCurrencyAct>()
        coEvery { baseCurrencyAct(Unit) } returns "USD"
        val allTrnsAct = mockk<AllTrnsAct>()
        coEvery { allTrnsAct(Unit) } returns emptyList()
        val categoryRepository = mockk<CategoryRepository>()
        coEvery { categoryRepository.findAll() } returns emptyList()
        val withDividersAct = mockk<TrnsWithDateDivsAct>()
        coEvery { withDividersAct(any()) } coAnswers {
            when (calls.incrementAndGet()) {
                1 -> {
                    delay(400)
                    listOf(old)
                }

                else -> listOf(newest)
            }
        }
        val viewModel = SearchViewModel(
            trnsWithDateDivsAct = withDividersAct,
            accountsAct = accountsAct,
            categoryRepository = categoryRepository,
            baseCurrencyAct = baseCurrencyAct,
            allTrnsAct = allTrnsAct,
            features = mockk(relaxed = true),
        )

        viewModel.runAsyncTest { state ->
            viewModel.onEvent(SearchEvent.Search("a"))
            eventually(5.seconds) { calls.get() shouldBe 1 }
            viewModel.onEvent(SearchEvent.Search("ab"))
            delay(800)

            state().transactions shouldBe listOf(newest)
        }
    }
}
