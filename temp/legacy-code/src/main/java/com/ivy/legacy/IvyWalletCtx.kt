package com.ivy.legacy

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ivy.base.legacy.SharedPrefs
import com.ivy.data.model.Category
import com.ivy.base.legacy.Theme
import com.ivy.legacy.data.model.AccountData
import com.ivy.legacy.datamodel.Account
import com.ivy.ui.kit.model.AccountUi
import java.util.*
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Latest account order (and optional full membership for a current period) published by Accounts,
 * front to back. Backed by Compose state so Home draws the new order on frame 0 of a return.
 */
@Suppress("DataClassDefaultValues")
data class WalletSnapshot(
    val orderedIds: List<UUID>,
    val isOwnOrder: Boolean,
    val accounts: List<AccountUi>?,
    val baseCurrency: String?,
    val unfilled: Set<UUID>,
    val isNewApp: Boolean,
    val ratedIds: Set<UUID>?,
    /** Monotonic sequence taken before the DB read that produced [accounts]. */
    val balancesSeq: Long = 0L,
)

@Deprecated("Legacy code. Don't use it, please.")
@Singleton
class IvyWalletCtx @Inject constructor() {
    var theme: Theme by mutableStateOf(Theme.LIGHT)
        private set

    fun switchTheme(theme: Theme) {
        this.theme = theme
    }

    /** Whether dark means pure black. Dark is always pure black since 3.0; backups keep the value. */
    var amoledDark: Boolean by mutableStateOf(false)
        private set

    fun switchAmoledDark(enabled: Boolean) {
        amoledDark = enabled
    }

    // ------------------------------------------ State ---------------------------------------------
    @Deprecated("Legacy code. Don't use it, please.")
    var startDayOfMonth = 1
        private set

    @Deprecated("Legacy code. Don't use it, please.")
    fun setStartDayOfMonth(day: Int) {
        if (day == startDayOfMonth) return
        startDayOfMonth = day
        // The month that was selected with the old start day can be another one now
        selectedPeriod = com.ivy.legacy.data.model.TimePeriod.currentMonth(startDayOfMonth = day)
    }

    // ---------------------- Optimization  ----------------------------
    @Deprecated("Legacy code. Don't use it, please.")
    val categoryMap: MutableMap<UUID, Category> = mutableMapOf()

    @Deprecated("Legacy code. Don't use it, please.")
    val accountMap: MutableMap<UUID, Account> = mutableMapOf()

    /** The last known balances, so that an account opens with its number. */
    var accountsData: List<AccountData> = emptyList()

    /** Keeps the other accounts, because [loaded] does not need to have all of them. */
    fun updateBalances(loaded: List<AccountData>) {
        val known = accountsData.associateBy { it.account.id }
        val updated = loaded.map { new ->
            known[new.account.id]
                ?.copy(balance = new.balance, balanceBaseCurrency = new.balanceBaseCurrency)
                ?: new
        }.associateBy { it.account.id }
        accountsData = (known + updated).values.toList()
    }
    // ---------------------- Optimization  ----------------------------

    @Deprecated("Legacy code. Don't use it, please.")
    var dataBackupCompleted = false

    @Deprecated("Legacy code. Don't use it, please.")
    fun initStartDayOfMonthInMemory(sharedPrefs: SharedPrefs): Int {
        setStartDayOfMonth(sharedPrefs.getInt(SharedPrefs.START_DATE_OF_MONTH, 1))
        return startDayOfMonth
    }

    @Deprecated("Legacy code. Don't use it, please.")
    var selectedPeriod: com.ivy.legacy.data.model.TimePeriod =
        com.ivy.legacy.data.model.TimePeriod.currentMonth(
            startDayOfMonth = startDayOfMonth // this is default value
        )

    @Deprecated("Legacy code. Don't use it, please.")
    private var selectedPeriodInitialized = false

    @Deprecated("Legacy code. Don't use it, please.")
    fun initSelectedPeriodInMemory(
        startDayOfMonth: Int,
        forceReinitialize: Boolean = false
    ): com.ivy.legacy.data.model.TimePeriod {
        if (!selectedPeriodInitialized || forceReinitialize) {
            selectedPeriod = com.ivy.legacy.data.model.TimePeriod.currentMonth(
                startDayOfMonth = startDayOfMonth
            )
            selectedPeriodInitialized = true
        }

        return selectedPeriod
    }

    @Deprecated("Legacy code. Don't use it, please.")
    fun updateSelectedPeriodInMemory(period: com.ivy.legacy.data.model.TimePeriod) {
        selectedPeriod = period
    }

    @Deprecated("Legacy code. Don't use it, please.")
    var mainTab by mutableStateOf(com.ivy.legacy.data.model.MainTab.HOME)
        private set

    @Deprecated("Legacy code. Don't use it, please.")
    fun selectMainTab(tab: com.ivy.legacy.data.model.MainTab) {
        mainTab = tab
    }

    /** The part of Insight that is open. Set it before [selectMainTab] to come to another one. */
    var insightPage by mutableStateOf(com.ivy.legacy.data.model.InsightPage.Categories)

    /** The sheet of Tren that another page asks for (number in tren.md). Tren reads it and sets null. */
    var trendSheet: Int? by mutableStateOf(null)

    /** True once the first full Home frame has its data, so the system splash can hand over. */
    var isHomeReady: Boolean by mutableStateOf(false)

    /** Live account order published by Accounts for zero-lag return transitions to Home. */
    var walletSnapshot: WalletSnapshot? by mutableStateOf(null)
        private set

    private val loadSeq = AtomicLong(0L)

    /** Monotonic sequence taken before a DB read so older snapshots never overwrite newer balances. */
    fun nextLoadSeq(): Long = loadSeq.incrementAndGet()

    fun updateWalletSnapshot(snapshot: WalletSnapshot?) {
        walletSnapshot = snapshot
    }
    // ------------------------------------------ State ---------------------------------------------

    @Deprecated("Legacy code. Don't use it, please.")
    lateinit var openFile: (onOpened: (Uri) -> Unit) -> Unit

    // Testing --------------------------------------------------------------------------------------
    @Deprecated("Legacy code. Don't use it, please.")
    fun reset() {
        mainTab = com.ivy.legacy.data.model.MainTab.HOME
        insightPage = com.ivy.legacy.data.model.InsightPage.Categories
        trendSheet = null
        startDayOfMonth = 1
        accountsData = emptyList()
        isHomeReady = false
        walletSnapshot = null
        loadSeq.set(0L)
        initSelectedPeriodInMemory(startDayOfMonth, forceReinitialize = true)
    }
}
