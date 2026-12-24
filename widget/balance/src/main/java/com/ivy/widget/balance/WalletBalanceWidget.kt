package com.ivy.widget.balance

import android.annotation.SuppressLint
import android.appwidget.AppWidgetManager
import android.content.Context
import android.icu.text.DecimalFormat
import androidx.annotation.Keep
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.currentState
import androidx.glance.state.PreferencesGlanceStateDefinition
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.model.TransactionType
import com.ivy.base.time.TimeConverter
import com.ivy.base.time.TimeProvider
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.domain.AppStarter
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.data.model.toCloseTimeRange
import com.ivy.legacy.utils.format
import com.ivy.legacy.utils.shortenAmount
import com.ivy.wallet.domain.action.account.AccountsAct
import com.ivy.wallet.domain.action.settings.SettingsAct
import com.ivy.wallet.domain.action.wallet.CalcIncomeExpenseAct
import com.ivy.wallet.domain.action.wallet.CalcWalletBalanceAct
import com.ivy.wallet.domain.data.IvyCurrency
import com.ivy.widgets.WidgetBase
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import timber.log.Timber
import kotlin.coroutines.cancellation.CancellationException
import javax.inject.Inject
import kotlin.math.abs

const val THOUSAND = 1000
private const val HiddenAmount = "****"

object PrefsKey {
    const val APP_LOCKED = "appLocked"
    const val BALANCE = "balance_v2"
    const val CURRENCY = "currency"
    const val INCOME = "income_v2"
    const val EXPENSE = "expense_v2"
    const val HIDE_BALANCE = "hideBalance"
    const val HIDE_INCOME = "hideIncome"
}

class WalletBalanceWidget(
    private val getAppStarter: () -> AppStarter,
) : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Responsive(setOf(CompactWidget, TallWidget))

    @Composable
    fun formatBalance(balance: Double, currency: String): String {
        val formattedBalance = remember(balance, currency) {
            if (abs(balance) < THOUSAND && !isCrypto(currency)) {
                DecimalFormat("###,###.##").format(balance)
            } else {
                formatAmount(balance, currency)
            }
        }
        return formattedBalance
    }

    /** Two decimals would show 0 for a small crypto amount. */
    private fun formatAmount(amount: Double, currency: String): String =
        if (abs(amount) < THOUSAND && isCrypto(currency)) {
            amount.format(currency)
        } else {
            shortenAmount(amount, currency)
        }

    private fun isCrypto(currency: String): Boolean =
        IvyCurrency.fromCode(currency)?.isCrypto == true

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            val prefs = currentState<Preferences>()
            val appLocked = prefs[booleanPreferencesKey(PrefsKey.APP_LOCKED)] ?: false
            val balance = prefs[doublePreferencesKey(PrefsKey.BALANCE)] ?: 0.00
            val currency = prefs[stringPreferencesKey(PrefsKey.CURRENCY)] ?: "USD"
            val income = prefs[doublePreferencesKey(PrefsKey.INCOME)] ?: 0.00
            val expense = prefs[doublePreferencesKey(PrefsKey.EXPENSE)] ?: 0.00
            val hideBalance = prefs[booleanPreferencesKey(PrefsKey.HIDE_BALANCE)] ?: false
            val hideIncome = prefs[booleanPreferencesKey(PrefsKey.HIDE_INCOME)] ?: false

            WalletBalanceWidgetContent(
                appLocked = appLocked,
                balance = if (hideBalance) HiddenAmount else formatBalance(balance, currency),
                currency = currency,
                income = if (hideIncome) HiddenAmount else formatAmount(income, currency),
                expense = formatAmount(expense, currency),
                // Start the activity directly instead of from a callback, which
                // Android 15+ may block as a background activity launch.
                onIncomeClick = actionStartActivity(
                    getAppStarter().addTransactionStartIntent(TransactionType.INCOME)
                ),
                onExpenseClick = actionStartActivity(
                    getAppStarter().addTransactionStartIntent(TransactionType.EXPENSE)
                ),
                onTransferClick = actionStartActivity(
                    getAppStarter().addTransactionStartIntent(TransactionType.TRANSFER)
                ),
                onWidgetClick = actionStartActivity(getAppStarter().defaultStartIntent()),
            )
        }
    }
}

@Keep
@AndroidEntryPoint
class WalletBalanceWidgetReceiver : GlanceAppWidgetReceiver() {
    companion object {
        fun updateBroadcast(context: Context) {
            WidgetBase.updateBroadcast(context, WalletBalanceWidgetReceiver::class.java)
        }
    }

    override val glanceAppWidget: GlanceAppWidget = WalletBalanceWidget(
        getAppStarter = { appStarter }
    )
    private val coroutineScope = MainScope()

    @Inject
    lateinit var appStarter: AppStarter

    @Inject
    lateinit var walletBalanceAct: CalcWalletBalanceAct

    @Inject
    lateinit var settingsAct: SettingsAct

    @Inject
    lateinit var settingsDao: SettingsDao

    @Inject
    lateinit var accountsAct: AccountsAct

    @Inject
    lateinit var calcIncomeExpenseAct: CalcIncomeExpenseAct

    @Inject
    lateinit var ivyContext: com.ivy.legacy.IvyWalletCtx

    @Inject
    lateinit var sharedPrefs: SharedPrefs

    @Inject
    lateinit var timeProvider: TimeProvider

    @Inject
    lateinit var timeConverter: TimeConverter

    @SuppressLint("MissingSuperCall")
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        // Not super.onUpdate: it takes the one goAsync() of this broadcast and finishes it
        // before the numbers are calculated, and then the process may be killed.
        val pendingResult = goAsync()
        coroutineScope.launch {
            try {
                updateData(context, appWidgetIds)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Balance widget update failed")
            } finally {
                pendingResult?.finish()
            }
        }
    }

    private suspend fun updateData(context: Context, appWidgetIds: IntArray) {
        val manager = GlanceAppWidgetManager(context)
        val glanceIds = appWidgetIds.map { manager.getGlanceIdBy(it) }
        // No settings row: before onboarding, or after all data was deleted
        if (settingsDao.findFirstOrNull() == null) {
            clearData(context, glanceIds)
            return
        }
        val settings = settingsAct(Unit)
        val appLocked = com.ivy.legacy.utils.ioThread {
            sharedPrefs.getBoolean(
                SharedPrefs.APP_LOCK_ENABLED,
                false
            )
        }
        val hideBalance = sharedPrefs.getBoolean(SharedPrefs.HIDE_CURRENT_BALANCE, false)
        val hideIncome = sharedPrefs.getBoolean(SharedPrefs.HIDE_INCOME, false)
        val currency = settings.baseCurrency
        val balance = walletBalanceAct(CalcWalletBalanceAct.Input(baseCurrency = currency))
        val accounts = accountsAct(Unit)
        // This process may have started for the widget alone, so read the start day here
        val startDayOfMonth = ivyContext.initStartDayOfMonthInMemory(sharedPrefs)
        val period = TimePeriod.currentMonth(startDayOfMonth)
        val incomeExpense = calcIncomeExpenseAct(
            CalcIncomeExpenseAct.Input(
                baseCurrency = settings.baseCurrency,
                accounts = accounts,
                range = period.toRange(
                    startDateOfMonth = startDayOfMonth,
                    timeConverter = timeConverter,
                    timeProvider = timeProvider,

                    ).toCloseTimeRange()
            )
        )

        glanceIds.forEach {
            updateAppWidgetState(
                context,
                PreferencesGlanceStateDefinition,
                it
            ) { pref ->
                pref.toMutablePreferences().apply {
                    this[booleanPreferencesKey(PrefsKey.APP_LOCKED)] = appLocked
                    this[booleanPreferencesKey(PrefsKey.HIDE_BALANCE)] = hideBalance
                    this[booleanPreferencesKey(PrefsKey.HIDE_INCOME)] = hideIncome
                    this[doublePreferencesKey(PrefsKey.BALANCE)] =
                        balance.toDouble()
                    this[stringPreferencesKey(PrefsKey.CURRENCY)] = currency
                    this[doublePreferencesKey(PrefsKey.INCOME)] =
                        incomeExpense.income.toDouble()
                    this[doublePreferencesKey(PrefsKey.EXPENSE)] =
                        incomeExpense.expense.toDouble()
                }
            }
            glanceAppWidget.update(context, it)
        }
    }

    private suspend fun clearData(context: Context, glanceIds: List<GlanceId>) {
        glanceIds.forEach {
            updateAppWidgetState(context, PreferencesGlanceStateDefinition, it) {
                emptyPreferences()
            }
            glanceAppWidget.update(context, it)
        }
    }
}
