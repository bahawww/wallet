package com.ivy.widget.balance

import android.annotation.SuppressLint
import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.annotation.Keep
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.currentState
import androidx.glance.state.PreferencesGlanceStateDefinition
import arrow.core.toOption
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.time.TimeConverter
import com.ivy.base.time.TimeProvider
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.repository.AccountRepository
import com.ivy.domain.AppStarter
import com.ivy.domain.usecase.account.AccountOrder
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.data.model.toCloseTimeRange
import com.ivy.legacy.utils.ioThread
import com.ivy.wallet.domain.action.account.AccountsAct
import com.ivy.wallet.domain.action.account.CalcAccBalanceAct
import com.ivy.wallet.domain.action.exchange.ExchangeAct
import com.ivy.wallet.domain.action.settings.SettingsAct
import com.ivy.wallet.domain.action.viewmodel.home.HasTrnsAct
import com.ivy.wallet.domain.action.wallet.CalcIncomeExpenseAct
import com.ivy.wallet.domain.action.wallet.CalcWalletBalanceAct
import com.ivy.wallet.domain.pure.exchange.ExchangeData
import com.ivy.widgets.WidgetBase
import com.ivy.widgets.skinBitmap
import com.ivy.widgets.widgetSizes
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.math.BigDecimal
import java.util.UUID
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException

class WalletBalanceWidget(
    private val getAppStarter: () -> AppStarter,
) : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val sizes = widgetSizes(context, GlanceAppWidgetManager(context).getAppWidgetId(id))
        val prefs: Preferences =
            getAppWidgetState(context, PreferencesGlanceStateDefinition, id)
        val fontScale = context.resources.configuration.fontScale
        withContext(Dispatchers.Default) {
            val state = balanceState(prefs)
            sizes.forEach {
                skinBitmap(context, balanceSkin(state, it, fontScale), it, sizes.size)
            }
        }
        provideContent {
            WalletBalanceContent(
                state = balanceState(currentState()),
                appStarter = getAppStarter(),
                count = sizes.size,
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
    lateinit var accountRepository: AccountRepository

    @Inject
    lateinit var calcAccBalanceAct: CalcAccBalanceAct

    @Inject
    lateinit var exchangeAct: ExchangeAct

    @Inject
    lateinit var accountOrder: AccountOrder

    @Inject
    lateinit var hasTrnsAct: HasTrnsAct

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
        val data = if (settingsDao.findFirstOrNull() == null) notSetUp() else calculate()
        glanceIds.forEach {
            updateAppWidgetState(context, PreferencesGlanceStateDefinition, it) { _ -> data }
            glanceAppWidget.update(context, it)
        }
    }

    private fun notSetUp(): Preferences = mutablePreferencesOf().apply {
        this[booleanPreferencesKey(PrefsKey.SETUP)] = false
    }

    private suspend fun calculate(): Preferences {
        val settings = settingsAct(Unit)
        val currency = settings.baseCurrency
        val balance = walletBalanceAct(CalcWalletBalanceAct.Input(baseCurrency = currency))
        // This process may have started for the widget alone, so read the start day here
        val startDayOfMonth = ivyContext.initStartDayOfMonthInMemory(sharedPrefs)
        val incomeExpense = calcIncomeExpenseAct(
            CalcIncomeExpenseAct.Input(
                baseCurrency = currency,
                accounts = accountsAct(Unit),
                range = TimePeriod.currentMonth(startDayOfMonth).toRange(
                    startDateOfMonth = startDayOfMonth,
                    timeConverter = timeConverter,
                    timeProvider = timeProvider,
                ).toCloseTimeRange()
            )
        )
        val accounts = accountRepository.findAll()
        val unfilled = unfilledAccounts()
        val balances = balancesInBase(accounts, currency)
        val sorted = accountOrder.sorted(
            accounts = accounts,
            balances = balances,
            newApp = unfilled.isNotEmpty() || !hasTrnsAct(Unit),
        )
        val appLocked = ioThread { sharedPrefs.getBoolean(SharedPrefs.APP_LOCK_ENABLED, false) }
        return mutablePreferencesOf().apply {
            this[booleanPreferencesKey(PrefsKey.SETUP)] = true
            this[booleanPreferencesKey(PrefsKey.APP_LOCKED)] = appLocked
            this[booleanPreferencesKey(PrefsKey.HIDE_BALANCE)] =
                sharedPrefs.getBoolean(SharedPrefs.HIDE_CURRENT_BALANCE, false)
            this[booleanPreferencesKey(PrefsKey.HIDE_INCOME)] =
                sharedPrefs.getBoolean(SharedPrefs.HIDE_INCOME, false)
            this[doublePreferencesKey(PrefsKey.BALANCE)] = balance.toDouble()
            this[stringPreferencesKey(PrefsKey.CURRENCY)] = currency
            this[doublePreferencesKey(PrefsKey.INCOME)] = incomeExpense.income.toDouble()
            this[doublePreferencesKey(PrefsKey.EXPENSE)] = incomeExpense.expense.toDouble()
            this[stringPreferencesKey(PrefsKey.CARDS)] =
                cardsText(cardColors(sorted, balances.keys))
            this[booleanPreferencesKey(PrefsKey.NO_BALANCE)] =
                accounts.isNotEmpty() && accounts.all { it.id.value in unfilled }
        }
    }

    private fun unfilledAccounts(): Set<UUID> =
        sharedPrefs.getString(SharedPrefs.ACCOUNTS_WITHOUT_BALANCE, "").orEmpty()
            .split(",")
            .mapNotNull { runCatching { UUID.fromString(it) }.getOrNull() }
            .toSet()

    /** An account in a currency without a rate is left out. */
    private suspend fun balancesInBase(
        accounts: List<Account>,
        base: String,
    ): Map<AccountId, BigDecimal> = accounts.mapNotNull { account ->
        val balance = calcAccBalanceAct(CalcAccBalanceAct.Input(account)).balance
        exchangeAct(
            ExchangeAct.Input(
                data = ExchangeData(
                    baseCurrency = base,
                    fromCurrency = account.asset.code.toOption(),
                    toCurrency = base,
                ),
                amount = balance,
            )
        ).getOrNull()?.let { account.id to it }
    }.toMap()
}
