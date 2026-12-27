package com.ivy.wallet

import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import androidx.biometric.BiometricPrompt
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.legacy.Theme
import com.ivy.base.legacy.stringRes
import com.ivy.base.model.TransactionType
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.db.dao.write.WriteSettingsDao
import com.ivy.data.model.Expense
import com.ivy.data.model.Income
import com.ivy.data.model.TransactionId
import com.ivy.data.model.Transfer
import com.ivy.data.repository.CurrencyRepository
import com.ivy.data.repository.LegalRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.domain.usecase.exchange.SyncExchangeRatesUseCase
import com.ivy.domain.usecase.upgrade.UpgradeToWallet3
import com.ivy.frp.test.TestIdlingResource
import com.ivy.legacy.IvyWalletCtx
import com.ivy.legacy.utils.ioThread
import com.ivy.legacy.utils.readOnly
import com.ivy.navigation.BudgetScreen
import com.ivy.navigation.DisclaimerScreen
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.MainScreen
import com.ivy.navigation.Navigation
import com.ivy.navigation.OnboardingScreen
import com.ivy.ui.R
import com.ivy.wallet.domain.deprecated.logic.notification.TransactionReminderLogic
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import timber.log.Timber
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
@Suppress("LongParameterList", "TooManyFunctions")
class RootViewModel @Inject constructor(
    private val ivyContext: IvyWalletCtx,
    private val nav: Navigation,
    private val settingsDao: SettingsDao,
    private val settingsWriter: WriteSettingsDao,
    private val sharedPrefs: SharedPrefs,
    private val transactionReminderLogic: TransactionReminderLogic,
    private val legalRepo: LegalRepository,
    private val currencyRepository: CurrencyRepository,
    private val syncExchangeRatesUseCase: SyncExchangeRatesUseCase,
    private val transactionRepository: TransactionRepository,
    private val upgradeToWallet3: UpgradeToWallet3,
) : ViewModel() {

    companion object {
        const val EXTRA_ADD_TRANSACTION_TYPE = "add_transaction_type_extra"
        const val EXTRA_TRANSACTION_ID = "transaction_id"
        const val EXTRA_OPEN_BUDGETS = "open_budgets"

        const val USER_INACTIVITY_TIME_LIMIT = 60 // Time in seconds

        private const val MILLIS_IN_SECOND = 1000L
        private const val RATES_SYNC_INTERVAL = 60 * 60 * MILLIS_IN_SECOND
    }

    private var started = false

    // Held here so a picker result still reaches its caller after the activity is recreated
    var onFileCreated: ((Uri) -> Unit)? = null
    var onFileOpened: ((Uri) -> Unit)? = null
    var onDocumentCreated: ((Uri?) -> Unit)? = null

    private val _appLocked = MutableStateFlow<Boolean?>(null)
    val appLocked = _appLocked.readOnly()

    fun start(systemDarkMode: Boolean, intent: Intent) {
        // The activity calls this again after every recreation (theme, font, rotation)
        val firstStart = !started
        started = true

        viewModelScope.launch {
            TestIdlingResource.increment()

            ioThread {
                // Before the first screen reads a setting
                if (firstStart) upgradeToWallet3()

                // Before anything is on the screen: a late theme leaves the wrong color of the
                // status bar icons and a flash of the light theme
                initTheme(systemDarkMode)
                if (firstStart) openFirstScreen(intent)
            }

            TestIdlingResource.decrement()
        }
    }

    private suspend fun initTheme(systemDarkMode: Boolean) {
        var settings = settingsDao.findAll().firstOrNull()
        if (settings?.theme == Theme.AMOLED_DARK) {
            // AMOLED was a theme of its own. The switch first: a stop in between repeats this
            sharedPrefs.putBoolean(SharedPrefs.AMOLED_DARK_MODE, true)
            settings = settings.copy(theme = Theme.DARK)
            settingsWriter.save(settings)
        }
        ivyContext.switchAmoledDark(sharedPrefs.getBoolean(SharedPrefs.AMOLED_DARK_MODE, false))
        ivyContext.switchTheme(
            settings?.theme ?: if (systemDarkMode) Theme.DARK else Theme.LIGHT
        )

        ivyContext.initStartDayOfMonthInMemory(sharedPrefs = sharedPrefs)
    }

    private suspend fun openFirstScreen(intent: Intent) {
        // A widget starts the activity anew, but the navigation of the old one is still in memory
        nav.resetBackStack()
        if (isOnboardingCompleted()) {
            navigateOnboardedUser(intent)
        } else {
            nav.navigateTo(OnboardingScreen())
        }
        if (!legalRepo.isDisclaimerAccepted()) {
            nav.navigateTo(DisclaimerScreen())
        }

        // Shows the content or the lock
        _appLocked.value = sharedPrefs.getBoolean(SharedPrefs.APP_LOCK_ENABLED, false)
    }

    private suspend fun navigateOnboardedUser(intent: Intent) {
        // Also from a widget or the tile: some people never open the app another way
        transactionReminderLogic.scheduleReminder()
        if (!handleSpecialStart(intent)) {
            nav.navigateTo(MainScreen)
            openFromNotification(intent)
        }
    }

    private fun handleSpecialStart(intent: Intent): Boolean {
        val addTrnType: TransactionType? = intent.readExtra {
            getSerializableExtra(EXTRA_ADD_TRANSACTION_TYPE) as? TransactionType
                ?: getStringExtra(EXTRA_ADD_TRANSACTION_TYPE)?.let(TransactionType::valueOf)
        }

        if (addTrnType != null) {
            nav.navigateTo(
                EditTransactionScreen(
                    initialTransactionId = null,
                    type = addTrnType
                )
            )

            return true
        }

        return false
    }

    private suspend fun openFromNotification(intent: Intent) {
        val transactionId = intent.readExtra {
            getStringExtra(EXTRA_TRANSACTION_ID)?.let(UUID::fromString)
        }
        if (transactionId != null) {
            openTransaction(transactionId)
        } else if (intent.readExtra { getBooleanExtra(EXTRA_OPEN_BUDGETS, false) } == true) {
            nav.navigateTo(BudgetScreen)
        }
    }

    private suspend fun openTransaction(id: UUID) {
        val type = when (transactionRepository.findById(TransactionId(id))) {
            is Expense -> TransactionType.EXPENSE
            is Income -> TransactionType.INCOME
            is Transfer -> TransactionType.TRANSFER
            null -> return
        }
        nav.navigateTo(EditTransactionScreen(initialTransactionId = id, type = type))
    }

    // The activity is exported: another app can send extras that fail to parse or to unparcel
    @Suppress("SwallowedException", "TooGenericExceptionCaught")
    private fun <T> Intent.readExtra(read: Intent.() -> T): T? = try {
        read()
    } catch (e: RuntimeException) {
        null
    }

    @Suppress("EmptyFunctionBlock")
    fun handleBiometricAuthResult(
        onAuthSuccess: () -> Unit = {}
    ): BiometricPrompt.AuthenticationCallback {
        return object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                Timber.d(stringRes(R.string.authentication_succeeded))
                unlockApp()
                onAuthSuccess()
            }

            override fun onAuthenticationFailed() {
                Timber.d(stringRes(R.string.authentication_failed))
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
            }
        }
    }

    private fun isOnboardingCompleted(): Boolean {
        return sharedPrefs.getBoolean(SharedPrefs.ONBOARDING_COMPLETED, false)
    }

    // App Lock & UserInactivity --------------------------------------------------------------------
    fun isAppLockEnabled(): Boolean {
        return sharedPrefs.getBoolean(SharedPrefs.APP_LOCK_ENABLED, false)
    }

    fun isAppLocked(): Boolean {
        // by default we assume that the app is locked
        return appLocked.value ?: true
    }

    fun lockApp() {
        _appLocked.value = true
    }

    fun unlockApp() {
        _appLocked.value = false
    }

    private var ratesSyncedAt: Long? = null

    /** The main screen syncs them when it opens. This is for an app that stays in memory. */
    fun syncExchangeRatesOnResume(now: Long = SystemClock.elapsedRealtime()) {
        val syncedAt = ratesSyncedAt
        if (syncedAt == null) {
            ratesSyncedAt = now
            return
        }
        if (now - syncedAt < RATES_SYNC_INTERVAL || !isOnboardingCompleted()) return
        viewModelScope.launch {
            ioThread {
                syncExchangeRatesUseCase.sync(currencyRepository.getBaseCurrency())
            }.onRight { ratesSyncedAt = now }
        }
    }

    private var inactiveSince: Long? = null

    // Wall time since boot: a counting coroutine stops in deep sleep or a frozen process
    fun startUserInactiveTimeCounter(now: Long = SystemClock.elapsedRealtime()) {
        if (inactiveSince == null) inactiveSince = now
    }

    fun checkUserInactiveTimeStatus(now: Long = SystemClock.elapsedRealtime()) {
        val since = inactiveSince ?: return
        inactiveSince = null
        if (now - since >= USER_INACTIVITY_TIME_LIMIT * MILLIS_IN_SECOND) {
            lockApp()
        }
    }
}
