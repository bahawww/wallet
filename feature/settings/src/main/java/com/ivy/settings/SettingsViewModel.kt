package com.ivy.settings

import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.legacy.refreshWidget
import com.ivy.base.legacy.Theme
import com.ivy.base.time.TimeConverter
import com.ivy.base.time.TimeProvider
import com.ivy.data.backup.AutoBackupResult
import com.ivy.data.backup.BackupDataUseCase
import com.ivy.data.db.dao.read.BudgetDao
import com.ivy.data.db.dao.read.LoanDao
import com.ivy.data.db.dao.read.PlannedPaymentRuleDao
import com.ivy.data.db.dao.read.SavingsGoalDao
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.db.dao.write.WriteSettingsDao
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.domain.usecase.csv.ExportCsvUseCase
import com.ivy.domain.usecase.exchange.ChangeBaseCurrency
import com.ivy.legacy.IvyWalletCtx
import com.ivy.legacy.LogoutLogic
import com.ivy.legacy.backup.AutoBackup
import com.ivy.legacy.backup.AutoBackupFrequency
import com.ivy.legacy.backup.AutoBackupSettings
import com.ivy.wallet.domain.action.global.StartDayOfMonthAct
import com.ivy.wallet.domain.action.global.UpdateStartDayOfMonthAct
import com.ivy.wallet.domain.action.settings.SettingsAct
import com.ivy.legacy.domain.action.settings.UpdateSettingsAct
import com.ivy.legacy.ui.kit.NotificationKind
import com.ivy.ui.ComposeViewModel
import com.ivy.ui.kit.filter.ExportKind
import com.ivy.ui.kit.filter.FileExporter
import com.ivy.widget.balance.WalletBalanceWidgetReceiver
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

private val CsvTime = DateTimeFormatter.ofPattern("yyyyMMdd-HHmm", Locale.ROOT)

@Stable
@SuppressLint("StaticFieldLeak")
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsDao: SettingsDao,
    private val settingsWriter: WriteSettingsDao,
    private val settingsAct: SettingsAct,
    private val updateSettingsAct: UpdateSettingsAct,
    private val ivyContext: IvyWalletCtx,
    private val sharedPrefs: SharedPrefs,
    private val startDayOfMonthAct: StartDayOfMonthAct,
    private val updateStartDayOfMonthAct: UpdateStartDayOfMonthAct,
    private val changeBaseCurrency: ChangeBaseCurrency,
    private val logoutLogic: LogoutLogic,
    private val autoBackup: AutoBackup,
    private val backupDataUseCase: BackupDataUseCase,
    private val exportCsvUseCase: ExportCsvUseCase,
    private val transactionRepository: TransactionRepository,
    private val accountRepository: AccountRepository,
    private val ruleDao: PlannedPaymentRuleDao,
    private val budgetDao: BudgetDao,
    private val goalDao: SavingsGoalDao,
    private val loanDao: LoanDao,
    private val timeProvider: TimeProvider,
    private val timeConverter: TimeConverter,
    @ApplicationContext private val context: Context,
) : ComposeViewModel<SettingsState, SettingsEvent>() {

    private var theme by mutableStateOf<Theme?>(null)
    private var name by mutableStateOf<String?>(null)
    private var currencyCode by mutableStateOf<String?>(null)
    private var startDay by mutableStateOf<Int?>(null)
    private var notifyingKinds by mutableStateOf<ImmutableSet<NotificationKind>?>(null)
    private var lockApp by mutableStateOf<Boolean?>(null)
    private var hideBalance by mutableStateOf(false)
    private var hideTotalBalance by mutableStateOf(false)
    private var hideAccountBalances by mutableStateOf(false)
    private var lastBackupAt by mutableStateOf<Long?>(null)
    private var deletion by mutableStateOf<DeletePrompt?>(null)
    private var isDeleting by mutableStateOf(false)
    private var refreshJob: Job? = null

    private val exporter by lazy { FileExporter(viewModelScope, context.contentResolver) }

    @Composable
    override fun uiState(): SettingsState {
        LaunchedEffect(Unit) { reload() }
        val automatic = autoBackup.settings.collectAsState().value
        val export = exporter.job.collectAsState().value

        return SettingsState(
            theme = theme,
            name = name,
            currencyCode = currencyCode,
            startDay = startDay,
            notifyingKinds = notifyingKinds,
            lockApp = lockApp,
            hideBalance = hideBalance,
            hideTotalBalance = hideTotalBalance,
            hideAccountBalances = hideAccountBalances,
            backup = backupValue(lastBackupAt, automatic?.lastSuccess),
            autoBackup = autoBackupValue(automatic),
            deletion = deletion,
            isDeleting = isDeleting,
            export = export,
        )
    }

    override fun onEvent(event: SettingsEvent) {
        when (event) {
            SettingsEvent.Refresh -> reload()
            is SettingsEvent.SetCurrency -> setCurrency(event.newCurrency)
            is SettingsEvent.SetName -> saveName(event.newName)
            is SettingsEvent.SetTheme -> saveTheme(event.theme)
            is SettingsEvent.SetHideCurrentBalance -> {
                hideBalance = event.hideCurrentBalance
                putPrivacy(SharedPrefs.HIDE_CURRENT_BALANCE, event.hideCurrentBalance)
            }

            is SettingsEvent.SetHideTotalBalance -> {
                hideTotalBalance = event.hideTotalBalance
                putPrivacy(SharedPrefs.HIDE_TOTAL_BALANCE, event.hideTotalBalance)
            }

            is SettingsEvent.SetHideAccountBalances -> {
                hideAccountBalances = event.hideAccountBalances
                putPrivacy(SharedPrefs.HIDE_ACCOUNT_BALANCES, event.hideAccountBalances)
            }

            is SettingsEvent.SetStartDateOfMonth -> setStartDateOfMonth(event.startDate)
            is SettingsEvent.ExportToCsv -> exportToCsv(event)
            is SettingsEvent.BackupData -> backupData(event)
            is SettingsEvent.RetryExport -> exporter.retry(event.root)
            is SettingsEvent.ShareExport -> exporter.share(event.root)
            SettingsEvent.CloseExport -> exporter.close()
            SettingsEvent.AskDelete -> viewModelScope.launch { deletion = deletePrompt() }
            SettingsEvent.CancelDelete -> deletion = null
            is SettingsEvent.DeleteAllUserData -> deleteAllUserData(event.onDone)
        }
    }

    private fun reload() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch { refresh() }
    }

    private suspend fun refresh() {
        val settings = settingsDao.findFirst()
        name = settings.name
        currencyCode = settings.currency
        theme = settingsAct(Unit).theme
        startDay = startDayOfMonthAct(Unit)
        notifyingKinds = notifyingKinds()
        lockApp = sharedPrefs.getBoolean(SharedPrefs.APP_LOCK_ENABLED, false)
        hideBalance = sharedPrefs.getBoolean(SharedPrefs.HIDE_CURRENT_BALANCE, false)
        hideTotalBalance = sharedPrefs.getBoolean(SharedPrefs.HIDE_TOTAL_BALANCE, false)
        hideAccountBalances = sharedPrefs.getBoolean(SharedPrefs.HIDE_ACCOUNT_BALANCES, false)
        lastBackupAt = sharedPrefs.getLong(SharedPrefs.LAST_BACKUP_AT, 0L)
    }

    private fun notifyingKinds(): ImmutableSet<NotificationKind> = NotificationKind.entries
        .filter { sharedPrefs.getBoolean(it.prefsKey, false) }
        .toImmutableSet()

    private fun backupValue(manual: Long?, automatic: Instant?): BackupValue? {
        if (manual == null) return null
        val latest = listOfNotNull(
            manual.takeIf { it > 0 }?.let(Instant::ofEpochMilli),
            automatic,
        ).maxOrNull()
        return when {
            latest != null -> BackupValue.At(with(timeConverter) { latest.toLocalDate() })
            sharedPrefs.getBoolean(SharedPrefs.DATA_BACKUP_COMPLETED, false) -> BackupValue.NoTime
            else -> BackupValue.Never
        }
    }

    private fun autoBackupValue(settings: AutoBackupSettings?): AutoBackupValue = when {
        settings == null -> AutoBackupValue.Off
        settings.lastResult == AutoBackupResult.FAILED -> AutoBackupValue.Failed
        settings.lastResult == AutoBackupResult.FOLDER_LOST -> AutoBackupValue.FolderLost
        settings.frequency == AutoBackupFrequency.WEEKLY -> AutoBackupValue.Weekly
        else -> AutoBackupValue.Daily
    }

    /** No amount is converted. The widget and the other pages follow. */
    private fun setCurrency(newCurrency: String) {
        viewModelScope.launch {
            AssetCode.from(newCurrency).onRight {
                changeBaseCurrency(it)
                currencyCode = newCurrency
                refreshWidget(WalletBalanceWidgetReceiver::class.java)
            }
        }
    }

    private fun saveName(newName: String) {
        name = newName
        viewModelScope.launch {
            settingsWriter.save(settingsDao.findFirst().copy(name = newName))
        }
    }

    private fun saveTheme(newTheme: Theme) {
        viewModelScope.launch {
            updateSettingsAct(settingsAct.getSettings().copy(theme = newTheme))
            ivyContext.switchTheme(newTheme)
            theme = newTheme
        }
    }

    private fun putPrivacy(key: String, isHidden: Boolean) {
        viewModelScope.launch {
            sharedPrefs.putBoolean(key, isHidden)
            refreshWidget(WalletBalanceWidgetReceiver::class.java)
        }
    }

    private fun setStartDateOfMonth(day: Int) {
        viewModelScope.launch {
            updateStartDayOfMonthAct(day)
            startDay = startDayOfMonthAct(Unit)
            refreshWidget(WalletBalanceWidgetReceiver::class.java)
        }
    }

    private fun exportToCsv(event: SettingsEvent.ExportToCsv) {
        viewModelScope.launch {
            if (transactionRepository.findAll().isEmpty()) {
                event.onEmpty()
            } else {
                val fileName = "WalletExport_${CsvTime.format(timeProvider.localNow())}.csv"
                exporter.start(event.root, fileName, ExportKind.Csv.mime) { uri ->
                    exportCsvUseCase.exportToFile(outputFile = uri).onLeft { throw it.e }
                }
            }
        }
    }

    private fun backupData(event: SettingsEvent.BackupData) {
        val fileName = ExportKind.Backup.fileName(timeProvider.localNow())
        exporter.start(event.root, fileName, ExportKind.Backup.mime, isBackup = true) { uri ->
            backupDataUseCase.exportToFile(zipFileUri = uri)
            sharedPrefs.putBoolean(SharedPrefs.DATA_BACKUP_COMPLETED, true)
            ivyContext.dataBackupCompleted = true
            lastBackupAt = sharedPrefs.getLong(SharedPrefs.LAST_BACKUP_AT, 0L)
        }
    }

    private suspend fun deletePrompt(): DeletePrompt {
        val hasBackup = sharedPrefs.getLong(SharedPrefs.LAST_BACKUP_AT, 0L) > 0 ||
            autoBackup.settings.value?.lastSuccess != null ||
            sharedPrefs.getBoolean(SharedPrefs.DATA_BACKUP_COMPLETED, false)
        DeletedThing.entries.forEach { thing ->
            val count = count(thing)
            if (count > 0) return DeletePrompt(thing, count, hasBackup)
        }
        return DeletePrompt(thing = null, count = 0, hasBackup = hasBackup)
    }

    private suspend fun count(thing: DeletedThing): Int = when (thing) {
        DeletedThing.Transactions ->
            transactionRepository.countHappenedTransactions().value.toInt()

        DeletedThing.Subscriptions -> ruleDao.findAll().size
        DeletedThing.Budgets -> budgetDao.findAll().size
        DeletedThing.Goals -> goalDao.findAll().size
        DeletedThing.Debts -> loanDao.findAll().size
        DeletedThing.Accounts -> accountRepository.findAll().size
    }

    private fun deleteAllUserData(onDone: () -> Unit) {
        deletion = null
        isDeleting = true
        viewModelScope.launch {
            logoutLogic.logout()
            onDone()
            refreshWidget(WalletBalanceWidgetReceiver::class.java)
            isDeleting = false
        }
    }
}
