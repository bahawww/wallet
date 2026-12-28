package com.ivy.search

import android.content.Context
import com.ivy.base.legacy.SharedPrefs
import com.ivy.data.DataObserver
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.TagRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.domain.features.Features
import com.ivy.domain.money.MoneyContext
import com.ivy.domain.money.MoneyContextUseCase
import com.ivy.legacy.domain.action.category.SortedCategoriesAct
import com.ivy.ui.testing.kit.KitClock
import com.ivy.ui.testing.kit.KitFixtureDomain
import com.ivy.ui.testing.runAsyncTest
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import java.time.LocalDate
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import org.junit.Test

class SearchViewModelTest {
    private var saved = """["Kopi"]"""

    private fun viewModel(wait: Long = 0): SearchViewModel {
        val transactions = mockk<TransactionRepository>()
        coEvery { transactions.findAll() } coAnswers {
            delay(wait)
            KitFixtureDomain.transactions()
        }
        val accounts = mockk<AccountRepository>()
        coEvery { accounts.findAll() } returns KitFixtureDomain.accounts()
        val categories = mockk<CategoryRepository>()
        coEvery { categories.findAll() } returns KitFixtureDomain.categories()
        val tags = mockk<TagRepository>()
        coEvery { tags.findAll() } returns KitFixtureDomain.tags()
        val sorted = mockk<SortedCategoriesAct>()
        coEvery { sorted(null) } returns KitFixtureDomain.categories()
        val money = mockk<MoneyContextUseCase>()
        coEvery { money() } returns MoneyContext(
            today = LocalDate.of(2026, 12, 24),
            base = AssetCode.unsafe("IDR"),
            decimals = 0,
            knownCategories = emptySet(),
            dayOf = { LocalDate.EPOCH },
            toBase = { it.amount.value.toBigDecimal() },
        )
        val prefs = mockk<SharedPrefs>()
        val value = slot<String>()
        every { prefs.getString(SharedPrefs.RECENT_SEARCHES, any()) } answers { saved }
        every { prefs.putString(SharedPrefs.RECENT_SEARCHES, capture(value)) } answers { saved = value.captured }
        val features = mockk<Features>(relaxed = true)
        coEvery { features.showAccountColorsInTransactions.isEnabled(any()) } returns false
        val observer = DataObserver()
        return SearchViewModel(
            context = mockk<Context>(),
            transactionRepository = transactions,
            accountRepository = accounts,
            categoryRepository = categories,
            tagRepository = tags,
            sortedCategories = sorted,
            moneyContext = money,
            timeProvider = KitClock,
            prefs = prefs,
            dataObserver = observer,
            features = features,
        )
    }

    @Test
    fun `what is typed while the data is still read is what gets searched`() {
        val viewModel = viewModel(wait = 300)

        viewModel.runAsyncTest { state ->
            viewModel.onEvent(SearchEvent.Show("", SearchFixture.words))
            viewModel.onEvent(SearchEvent.Type("g"))
            viewModel.onEvent(SearchEvent.Type("gojek"))

            eventually(5.seconds) {
                state().result?.words shouldBe listOf("gojek")
            }
        }
    }

    @Test
    fun `a new screen starts without the results of the last one`() {
        val viewModel = viewModel()

        viewModel.runAsyncTest { state ->
            viewModel.onEvent(SearchEvent.Show("", SearchFixture.words))
            viewModel.onEvent(SearchEvent.Type("gojek"))
            eventually(5.seconds) { (state().result != null) shouldBe true }

            viewModel.onEvent(SearchEvent.Show("", SearchFixture.words))

            eventually(5.seconds) { state().result shouldBe null }
        }
    }

    @Test
    fun `the newest search is on top, once, and only five are kept`() {
        val viewModel = viewModel()

        viewModel.runAsyncTest { state ->
            viewModel.onEvent(SearchEvent.Show("", SearchFixture.words))
            listOf("a", "b", "c", "d", " KOPI ", "  ").forEach {
                viewModel.onEvent(SearchEvent.Remember(it))
            }

            eventually(5.seconds) { state().recent shouldBe listOf("KOPI", "d", "c", "b", "a") }

            viewModel.onEvent(SearchEvent.ForgetRecent)
            eventually(5.seconds) { state().recent shouldBe emptyList<String>() }
            saved shouldBe "[]"
        }
    }
}
