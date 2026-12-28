package com.ivy.onboarding.viewmodel

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.model.TransactionType
import com.ivy.data.repository.LegalRepository
import com.ivy.navigation.AfterAgree
import com.ivy.navigation.DisclaimerScreen
import com.ivy.navigation.EditAccountScreen
import com.ivy.navigation.ImportScreen
import com.ivy.navigation.IntroStart
import com.ivy.navigation.MainScreen
import com.ivy.navigation.Navigation
import com.ivy.navigation.OnboardingScreen
import com.ivy.navigation.Picked
import com.ivy.onboarding.IntroAccount
import com.ivy.onboarding.IntroCategory
import com.ivy.onboarding.IntroState
import com.ivy.onboarding.IntroStore
import com.ivy.onboarding.OnboardingEvent
import com.ivy.onboarding.OnboardingState
import com.ivy.ui.ComposeViewModel
import com.ivy.wallet.domain.deprecated.logic.PreloadDataLogic
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import timber.log.Timber
import java.util.UUID
import javax.inject.Inject

@Stable
@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val nav: Navigation,
    private val store: IntroStore,
    private val preload: PreloadDataLogic,
    private val legalRepo: LegalRepository,
    private val sharedPrefs: SharedPrefs,
) : ComposeViewModel<IntroState, OnboardingEvent>() {

    private var step by mutableStateOf(OnboardingState.First)
    private var isViewOnly by mutableStateOf(false)
    private var accounts by mutableStateOf<ImmutableList<IntroAccount>>(persistentListOf())
    private var categories by mutableStateOf<ImmutableList<IntroCategory>>(persistentListOf())
    private var currency by mutableStateOf("")
    private var failures by mutableIntStateOf(0)

    private var isStarted = false
    private val madeHere = mutableSetOf<UUID>()

    /** What was tapped is handled one after the other. */
    private val mutex = Mutex()

    val state: IntroState
        get() = IntroState(step, isViewOnly, accounts, categories, currency, failures)

    @Composable
    override fun uiState(): IntroState = state

    /** Once: a rotation or a way back from a form must not lose the choices. */
    fun start(screen: OnboardingScreen) {
        if (isStarted) return
        isStarted = true
        isViewOnly = screen.start == IntroStart.ViewOnly
        if (screen.start == IntroStart.Accounts) {
            step = OnboardingState.Accounts
            launch { loadAccounts() }
        }
    }

    /** Back on this step from the form of an account. */
    fun returned(result: Any?) {
        if (step == OnboardingState.First || currency.isEmpty()) return
        val id = (result as? Picked.Account)?.id
        if (id != null) madeHere += id
        launch { loadAccounts() }
    }

    override fun onEvent(event: OnboardingEvent) {
        when (event) {
            OnboardingEvent.Start -> agreeThen(AfterAgree.Start)
            OnboardingEvent.Import -> agreeThen(AfterAgree.Import)
            OnboardingEvent.Restore -> agreeThen(AfterAgree.Restore)
            OnboardingEvent.Continue -> nav.navigateTo(DisclaimerScreen(AfterAgree.ViewOnly))
            OnboardingEvent.Next -> launch { toCategories() }
            OnboardingEvent.Done -> launch { done() }
            OnboardingEvent.Back -> back()
            is OnboardingEvent.ToggleAccount -> changeAccount(event.key) { it.copy(isPicked = !it.isPicked) }
            is OnboardingEvent.PickAccount -> changeAccount(event.key) { it.copy(isPicked = true) }
            is OnboardingEvent.SetBalance ->
                changeAccount(event.key) { it.copy(typed = event.balance, isPicked = true) }

            is OnboardingEvent.OtherAccount -> nav.navigateTo(EditAccountScreen(accountId = event.id))
            is OnboardingEvent.ToggleCategory -> changeCategory(event.key) { it.copy(isPicked = !it.isPicked) }
            is OnboardingEvent.SaveCategory -> saveCategory(event)
        }
    }

    private var failed: (suspend () -> Unit)? = null

    /** The toast's "Coba lagi". */
    fun retry() {
        failed?.let(::launch)
    }

    /** A failed write keeps the page. */
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch {
            mutex.withLock {
                try {
                    block()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.e(e, "The intro could not be saved")
                    failed = block
                    failures++
                }
            }
        }
    }

    private fun agreeThen(next: AfterAgree) {
        launch {
            if (!legalRepo.isDisclaimerAccepted()) {
                nav.navigateTo(DisclaimerScreen(next))
                return@launch
            }
            when (next) {
                AfterAgree.Start -> {
                    preload.startEmpty()
                    openMain()
                }

                else -> {
                    preload.ensureSettings()
                    nav.navigateTo(
                        ImportScreen(launchedFromOnboarding = true, restoreBackup = next == AfterAgree.Restore)
                    )
                }
            }
        }
    }

    /** The import screen of the start page tells how it went. A failed one stays there. */
    fun importFinished(success: Boolean) {
        if (!success) return
        preload.finishImport()
        openMain()
    }

    private fun openMain() {
        nav.resetBackStack()
        nav.navigateTo(MainScreen)
    }

    private suspend fun loadAccounts() {
        currency = store.currency()
        val before = accounts.associateBy { it.key }
        accounts = store.accounts(currency).map { fresh ->
            val old = before[fresh.key]
            val isMadeHere = fresh.id in madeHere
            if (old == null || isMadeHere) {
                fresh.copy(typed = old?.typed)
            } else {
                fresh.copy(
                    // A suggestion that is not saved yet keeps its id
                    id = if (fresh.isNew) old.id else fresh.id,
                    isPicked = old.isPicked,
                    typed = old.typed,
                )
            }
        }.toImmutableList()
    }

    private suspend fun toCategories() {
        if (step != OnboardingState.Accounts) return
        if (categories.isEmpty()) categories = store.categories().toImmutableList()
        step = OnboardingState.Categories
    }

    private suspend fun done() {
        if (step != OnboardingState.Categories) return
        store.save(accounts, categories)
        sharedPrefs.putBoolean(SharedPrefs.INTRO_PICK_PENDING, false)
        openMain()
    }

    private fun back() {
        when (step) {
            OnboardingState.Categories -> step = OnboardingState.Accounts
            OnboardingState.Accounts -> launch {
                store.delete(madeHere.toSet())
                madeHere.clear()
                if (!nav.back()) openMain()
            }

            OnboardingState.First -> nav.back()
        }
    }

    private fun changeAccount(key: String, change: (IntroAccount) -> IntroAccount) {
        accounts = accounts.map {
            val changed = if (it.key == key) change(it) else it
            // Used accounts stay chosen
            if (changed.isUsed) changed.copy(isPicked = true) else changed
        }.toImmutableList()
    }

    private fun changeCategory(key: String, change: (IntroCategory) -> IntroCategory) {
        categories = categories.map {
            val changed = if (it.key == key) change(it) else it
            if (changed.isUsed) changed.copy(isPicked = true) else changed
        }.toImmutableList()
    }

    private fun saveCategory(event: OnboardingEvent.SaveCategory) {
        val name = event.name.trim()
        if (name.isEmpty()) return
        val key = event.key
        if (key != null) {
            changeCategory(key) {
                val isSame = it.name == name && it.icon == event.icon
                it.copy(name = name, icon = event.icon, isChanged = it.isChanged || !isSame)
            }
        } else {
            val id = UUID.randomUUID()
            categories = (categories + newCategory(id, name, event.icon)).toImmutableList()
        }
    }

    private fun newCategory(id: UUID, name: String, icon: String): IntroCategory = IntroCategory(
        key = id.toString(),
        id = id,
        name = name,
        icon = icon,
        type = TransactionType.EXPENSE,
        suggestion = null,
        isPicked = true,
        isNew = true,
        isChanged = false,
        isUsed = false,
    )
}
