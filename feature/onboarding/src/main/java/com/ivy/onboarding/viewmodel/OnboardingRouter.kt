package com.ivy.onboarding.viewmodel

import androidx.compose.runtime.MutableState
import com.ivy.base.legacy.SharedPrefs
import com.ivy.data.model.Category
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.repository.CategoryRepository
import com.ivy.domain.usecase.exchange.SyncExchangeRatesUseCase
import com.ivy.legacy.data.model.AccountBalance
import com.ivy.legacy.utils.ioThread
import com.ivy.navigation.ImportScreen
import com.ivy.navigation.MainScreen
import com.ivy.navigation.Navigation
import com.ivy.navigation.OnboardingScreen
import com.ivy.onboarding.OnboardingState
import com.ivy.wallet.domain.data.IvyCurrency
import com.ivy.wallet.domain.deprecated.logic.PreloadDataLogic
import com.ivy.wallet.domain.deprecated.logic.model.CreateAccountData
import com.ivy.wallet.domain.deprecated.logic.model.CreateCategoryData
import com.ivy.wallet.domain.deprecated.logic.notification.TransactionReminderLogic
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class OnboardingRouter(
    private val state: MutableState<OnboardingState>,
    private val accounts: MutableState<ImmutableList<AccountBalance>>,
    private val accountSuggestions: MutableState<ImmutableList<CreateAccountData>>,
    private val categories: MutableState<ImmutableList<Category>>,
    private val categorySuggestions: MutableState<ImmutableList<CreateCategoryData>>,

    private val nav: Navigation,
    private val sharedPrefs: SharedPrefs,
    private val transactionReminderLogic: TransactionReminderLogic,
    private val preloadDataLogic: PreloadDataLogic,
    private val categoryRepository: CategoryRepository,
    private val syncExchangeRatesUseCase: SyncExchangeRatesUseCase,
    private val scope: CoroutineScope,
) {

    /** The accounts and the categories came from a file, so there is nothing more to set up. */
    private var dataImported = false

    private var completed = false

    /** Starts over after a finished run. Not at its end, or the leaving screen would change. */
    fun reopen() {
        if (completed) {
            completed = false
            state.value = OnboardingState.SPLASH
        }
    }

    fun initBackHandling(
        screen: OnboardingScreen,
    ) {
        nav.onBackPressed[screen] = {
            when (state.value) {
                OnboardingState.SPLASH -> {
                    // do nothing, consume back
                    true
                }

                OnboardingState.LOGIN -> {
                    // let the user exit the app
                    false
                }

                OnboardingState.CHOOSE_PATH -> {
                    state.value = OnboardingState.LOGIN
                    true
                }

                OnboardingState.CURRENCY -> {
                    state.value = OnboardingState.CHOOSE_PATH
                    true
                }

                OnboardingState.ACCOUNTS -> {
                    state.value = OnboardingState.CURRENCY
                    true
                }

                OnboardingState.CATEGORIES -> {
                    state.value = OnboardingState.ACCOUNTS
                    true
                }
            }
        }
    }

    // ------------------------------------- Step 0 - Splash ----------------------------------------
    suspend fun splashNext() {
        if (state.value == OnboardingState.SPLASH) {
            delay(1000)

            state.value = OnboardingState.LOGIN
        }
    }
    // ------------------------------------- Step 0 -------------------------------------------------

    // ------------------------------------- Step 1 - Login -----------------------------------------
    fun offlineAccountNext() {
        state.value = OnboardingState.CHOOSE_PATH
    }
    // ------------------------------------- Step 1 -------------------------------------------------

    // ------------------------------------- Step 2 - Choose path -----------------------------------
    fun startImport() {
        nav.navigateTo(
            ImportScreen(
                launchedFromOnboarding = true
            )
        )
    }

    fun importSkip() {
        state.value = OnboardingState.CURRENCY
    }

    fun importFinished(success: Boolean) {
        if (success) {
            dataImported = true
            state.value = OnboardingState.CURRENCY
        }
    }

    fun backupRestored(baseCurrency: IvyCurrency) {
        completeOnboarding(baseCurrency = baseCurrency)
    }

    fun startFresh() {
        dataImported = false
        state.value = OnboardingState.CURRENCY
    }
    // ------------------------------------- Step 2 -------------------------------------------------

    // ------------------------------------- Step 3 - Currency --------------------------------------
    suspend fun setBaseCurrencyNext(
        baseCurrency: IvyCurrency,
        accountsWithBalance: suspend () -> ImmutableList<AccountBalance>,
    ) {
        if (dataImported) {
            completeOnboarding(baseCurrency = baseCurrency)
        } else {
            routeToAccounts(
                baseCurrency = baseCurrency,
                accountsWithBalance = accountsWithBalance
            )
        }
    }
    // ------------------------------------- Step 3 -------------------------------------------------

    // ------------------------------------- Step 4 - Accounts --------------------------------------
    suspend fun accountsNext() {
        if (state.value != OnboardingState.ACCOUNTS) return
        routeToCategories()
    }

    suspend fun accountsSkip(accountsWithBalance: suspend () -> ImmutableList<AccountBalance>) {
        if (state.value != OnboardingState.ACCOUNTS) return
        ioThread {
            if (accountsWithBalance().isEmpty()) {
                preloadDataLogic.preloadAccounts()
            }
        }
        accounts.value = accountsWithBalance()
        routeToCategories()
    }
    // ------------------------------------- Step 4 -------------------------------------------------

    // ------------------------------------- Step 5 - Categories ------------------------------------
    fun categoriesNext(baseCurrency: IvyCurrency?) {
        if (state.value != OnboardingState.CATEGORIES) return
        completeOnboarding(baseCurrency = baseCurrency)
    }

    suspend fun categoriesSkip(baseCurrency: IvyCurrency?) {
        if (state.value != OnboardingState.CATEGORIES) return
        ioThread {
            if (categoryRepository.findAll().isEmpty()) {
                preloadDataLogic.preloadCategories()
            }
        }
        completeOnboarding(baseCurrency = baseCurrency)
    }
    // ------------------------------------- Step 5 -------------------------------------------------

    // -------------------------------------- Routes ------------------------------------------------
    private suspend fun routeToAccounts(
        baseCurrency: IvyCurrency,
        accountsWithBalance: suspend () -> ImmutableList<AccountBalance>,
    ) {
        val accounts = accountsWithBalance()
        this.accounts.value = accounts

        accountSuggestions.value =
            preloadDataLogic.accountSuggestions(baseCurrency.code)
        state.value = OnboardingState.ACCOUNTS
    }

    private suspend fun routeToCategories() {
        categories.value =
            ioThread { categoryRepository.findAll().toImmutableList() }
        categorySuggestions.value = preloadDataLogic.categorySuggestions()

        state.value = OnboardingState.CATEGORIES
    }

    private fun completeOnboarding(
        baseCurrency: IvyCurrency?
    ) {
        sharedPrefs.putBoolean(SharedPrefs.ONBOARDING_COMPLETED, true)

        navigateOutOfOnboarding()

        scope.launch {
            ioThread {
                transactionReminderLogic.scheduleReminder()

                AssetCode.from(baseCurrency?.code ?: IvyCurrency.getDefault().code)
                    .onRight {
                        syncExchangeRatesUseCase.sync(baseCurrency = it)
                    }
            }
        }

        completed = true
        dataImported = false
    }

    private fun navigateOutOfOnboarding() {
        nav.resetBackStack()
        nav.navigateTo(MainScreen)
    }
    // -------------------------------------- Routes ------------------------------------------------
}
