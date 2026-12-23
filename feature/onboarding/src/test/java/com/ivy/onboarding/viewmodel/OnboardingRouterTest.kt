package com.ivy.onboarding.viewmodel

import androidx.compose.runtime.mutableStateOf
import com.ivy.data.repository.CategoryRepository
import com.ivy.domain.usecase.exchange.SyncExchangeRatesUseCase
import com.ivy.legacy.data.model.AccountBalance
import com.ivy.navigation.Navigation
import com.ivy.onboarding.OnboardingState
import com.ivy.wallet.domain.data.IvyCurrency
import com.ivy.wallet.domain.deprecated.logic.PreloadDataLogic
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Test

class OnboardingRouterTest {
    private val categoryRepository = mockk<CategoryRepository>()
    private val preloadDataLogic = mockk<PreloadDataLogic>(relaxed = true)
    private val syncExchangeRates = mockk<SyncExchangeRatesUseCase>()

    private val state = mutableStateOf(OnboardingState.ACCOUNTS)

    private val router = OnboardingRouter(
        state = state,
        accounts = mutableStateOf(persistentListOf()),
        accountSuggestions = mutableStateOf(persistentListOf()),
        categories = mutableStateOf(persistentListOf()),
        categorySuggestions = mutableStateOf(persistentListOf()),
        nav = Navigation(),
        sharedPrefs = mockk(relaxed = true),
        transactionReminderLogic = mockk(relaxed = true),
        preloadDataLogic = preloadDataLogic,
        categoryRepository = categoryRepository,
        syncExchangeRatesUseCase = syncExchangeRates,
        scope = CoroutineScope(Dispatchers.Unconfined),
    )

    @Test
    fun `skipping accounts, going back and skipping again adds the default accounts once`() {
        coEvery { categoryRepository.findAll() } returns emptyList()
        every { preloadDataLogic.categorySuggestions() } returns persistentListOf()
        val accounts = mutableListOf<AccountBalance>()
        coEvery { preloadDataLogic.preloadAccounts() } answers { accounts += mockk<AccountBalance>() }

        runBlocking {
            router.accountsSkip { accounts.toImmutableList() }
            state.value = OnboardingState.ACCOUNTS
            router.accountsSkip { accounts.toImmutableList() }
        }

        coVerify(exactly = 1) { preloadDataLogic.preloadAccounts() }
    }

    @Test
    fun `default categories do not wait for the exchange rates download`() {
        coEvery { categoryRepository.findAll() } returns emptyList()
        coEvery { syncExchangeRates.sync(any()) } coAnswers { awaitCancellation() }

        state.value = OnboardingState.CATEGORIES
        runBlocking {
            withTimeoutOrNull(500) { router.categoriesSkip(IvyCurrency("USD", "Dollar", true)) }
        }

        coVerify(exactly = 1) { preloadDataLogic.preloadCategories() }
    }
}
