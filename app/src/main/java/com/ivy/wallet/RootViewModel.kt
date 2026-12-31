package com.ivy.wallet

import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.legacy.Theme
import com.ivy.base.model.TransactionType
import com.ivy.data.db.dao.read.PlannedPaymentRuleDao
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
import com.ivy.navigation.AutoBackupScreen
import com.ivy.navigation.BudgetScreen
import com.ivy.navigation.DisclaimerScreen
import com.ivy.navigation.EditPlannedScreen
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.MainScreen
import com.ivy.navigation.Navigation
import com.ivy.navigation.OnboardingScreen
import com.ivy.navigation.PlannedPaymentsScreen
import com.ivy.navigation.TemplatesScreen
import com.ivy.wallet.domain.deprecated.logic.notification.TransactionReminderLogic
import com.ivy.wallet.ui.applocked.AppLock
import com.ivy.wallet.ui.applocked.PinResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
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
    private val appLock: AppLock,
    private val plannedRules: PlannedPaymentRuleDao,
) : ViewModel() {

    companion object {
        const val EXTRA_ADD_TRANSACTION_TYPE = "add_transaction_type_extra"
        const val EXTRA_TRANSACTION_ID = "transaction_id"
        const val EXTRA_OPEN_BUDGETS = "open_budgets"
        const val EXTRA_OPEN_TEMPLATES = "open_templates"
        const val EXTRA_OPEN_AUTO_BACKUP = "open_auto_backup"
        const val EXTRA_OPEN_PLANNED = "open_planned"

        /** Away in a screen that Wallet opened (file picker, share, settings): this long without the PIN. */
        const val OPENED_BY_WALLET_LIMIT = 300 // seconds

        private const val MILLIS_IN_SECOND = 1000L
        private const val RATES_SYNC_INTERVAL = 60 * 60 * MILLIS_IN_SECOND
    }

    private var started = false
    private var lastSystemDark: Boolean? = null
    private var firstStartJob: Job? = null

    // Held here so a picker result still reaches its caller after the activity is recreated
    var onFileOpened: ((Uri) -> Unit)? = null
    var onDocumentCreated: ((Uri?) -> Unit)? = null

    private val _appLocked = MutableStateFlow<Boolean?>(null)
    val appLocked = _appLocked.readOnly()

    /** Counts the locks: each one starts its own PIN page. */
    var lockSession by mutableIntStateOf(0)
        private set

    /** The pages were on the screen since this app started: from then on they stay composed below a lock. */
    var wasUnlocked by mutableStateOf(false)
        private set

    /** The wallet lies over the app, for the picture in the recent apps. */
    var isCovered by mutableStateOf(false)
        private set

    /** A PIN was replaced on the lock: the app says so once it is open. */
    var isPinChanged by mutableStateOf(false)

    private var openedByWallet = false

    init {
        viewModelScope.launch {
            appLock.lockRequests.collect { lockApp() }
        }
    }

    fun start(systemDarkMode: Boolean, intent: Intent) {
        // The activity calls this again after every recreation (theme, font, rotation)
        val firstStart = !started
        if (!firstStart && lastSystemDark == systemDarkMode) return
        started = true
        lastSystemDark = systemDarkMode

        val job = viewModelScope.launch {
            TestIdlingResource.increment()
            if (!firstStart) firstStartJob?.join()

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
        if (firstStart) firstStartJob = job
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
        ivyContext.initSelectedPeriodInMemory(startDayOfMonth = ivyContext.startDayOfMonth)
    }

    /** True when launched from a widget, tile, shortcut or notification rather than the launcher icon. */
    fun hasSpecialStart(intent: Intent): Boolean =
        intent.readExtra { getSerializableExtra(EXTRA_ADD_TRANSACTION_TYPE) } != null ||
            intent.readExtra { getStringExtra(EXTRA_ADD_TRANSACTION_TYPE) } != null ||
            intent.readExtra { getStringExtra(EXTRA_TRANSACTION_ID) } != null ||
            listOf(
                EXTRA_OPEN_BUDGETS,
                EXTRA_OPEN_TEMPLATES,
                EXTRA_OPEN_AUTO_BACKUP,
                EXTRA_OPEN_PLANNED,
            ).any { extra -> intent.readExtra { getBooleanExtra(extra, false) } == true }

    private suspend fun openFirstScreen(intent: Intent) {
        // A widget starts the activity anew, but the navigation of the old one is still in memory
        nav.resetBackStack()
        if (isOnboardingCompleted()) {
            navigateOnboardedUser(intent)
            // Only for those who used the app before; the intro asks a new user itself
            if (!legalRepo.isDisclaimerAccepted()) {
                nav.navigateTo(DisclaimerScreen())
            }
        } else {
            nav.navigateTo(OnboardingScreen())
        }

        // Shows the content or the lock
        if (appLock.isEnabled) lockApp() else unlockApp()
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
        } else {
            listOf(
                EXTRA_OPEN_BUDGETS to BudgetScreen,
                EXTRA_OPEN_TEMPLATES to TemplatesScreen,
                EXTRA_OPEN_AUTO_BACKUP to AutoBackupScreen,
                EXTRA_OPEN_PLANNED to PlannedPaymentsScreen,
            ).firstOrNull { (extra, _) -> intent.readExtra { getBooleanExtra(extra, false) } == true }
                ?.let { (_, screen) -> nav.navigateTo(screen) }
        }
    }

    private suspend fun openTransaction(id: UUID) {
        val transaction = transactionRepository.findById(TransactionId(id))
        val type = when (transaction) {
            is Expense -> TransactionType.EXPENSE
            is Income -> TransactionType.INCOME
            is Transfer -> TransactionType.TRANSFER
            null -> return
        }
        // A bill of a subscription opens the subscription, as long as that is still there
        val rule = transaction.metadata.recurringRuleId?.let { plannedRules.findById(it) }
        nav.navigateTo(
            if (rule != null) {
                EditPlannedScreen(plannedPaymentRuleId = rule.id, type = rule.type)
            } else {
                EditTransactionScreen(initialTransactionId = id, type = type)
            }
        )
    }

    // The activity is exported: another app can send extras that fail to parse or to unparcel
    @Suppress("SwallowedException", "TooGenericExceptionCaught")
    private fun <T> Intent.readExtra(read: Intent.() -> T): T? = try {
        read()
    } catch (e: RuntimeException) {
        null
    }

    private fun isOnboardingCompleted(): Boolean {
        return sharedPrefs.getBoolean(SharedPrefs.ONBOARDING_COMPLETED, false)
    }

    // App Lock & UserInactivity --------------------------------------------------------------------
    fun isAppLockEnabled(): Boolean = appLock.isEnabled

    fun isAppLocked(): Boolean {
        // by default we assume that the app is locked
        return appLocked.value ?: true
    }

    fun lockApp() {
        if (_appLocked.value == true) return
        lockSession++
        _appLocked.value = true
    }

    fun unlockApp() {
        wasUnlocked = true
        // Clear inactivity only when the pause was our own auth prompt, not leaving the app
        if (openedByWallet) inactiveSince = null
        _appLocked.value = false
    }

    fun lockDone(result: PinResult) {
        if (result is PinResult.Saved) isPinChanged = result.isChange
        unlockApp()
    }

    /** A screen that Wallet opens itself is about to come. */
    fun leaveByWallet() {
        openedByWallet = true
    }

    /** It is over, also one that did not pause the app (the fingerprint). */
    fun cameBack() {
        // Keep the mark if the activity was paused during the prompt so resumed() consumes it
        if (inactiveSince == null) openedByWallet = false
    }

    fun paused(isRecreating: Boolean, now: Long = SystemClock.elapsedRealtime()) {
        // A rotation is not leaving
        if (!appLock.isEnabled || isRecreating) return
        startUserInactiveTimeCounter(now)
        isCovered = !openedByWallet
    }

    fun resumed(now: Long = SystemClock.elapsedRealtime()) {
        if (appLock.isEnabled) checkUserInactiveTimeStatus(now) else inactiveSince = null
        isCovered = false
        openedByWallet = false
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
        val limit = if (openedByWallet) OPENED_BY_WALLET_LIMIT else appLock.afterSeconds
        if (now - since >= limit * MILLIS_IN_SECOND) {
            lockApp()
        }
    }
}
