package com.ivy.settings

import android.net.Uri
import com.ivy.base.legacy.Theme
import com.ivy.domain.RootScreen
import com.ivy.legacy.backup.AutoBackupFrequency

sealed interface SettingsEvent {
    data class SetCurrency(val newCurrency: String) : SettingsEvent
    data class SetName(val newName: String) : SettingsEvent
    data class ExportToCsv(val rootScreen: RootScreen) : SettingsEvent
    data class BackupData(val rootScreen: RootScreen) : SettingsEvent

    sealed interface AutoBackupEvent : SettingsEvent

    /** [folder] is null when the picker was cancelled. */
    data class AutoBackupFolderPicked(val folder: Uri?) : AutoBackupEvent
    data object AutoBackupFolderPickerMissing : AutoBackupEvent
    data object TurnOffAutoBackup : AutoBackupEvent
    data class SetAutoBackupFrequency(val frequency: AutoBackupFrequency) : AutoBackupEvent
    data object BackUpNow : AutoBackupEvent
    data class SetTheme(val theme: Theme) : SettingsEvent
    data class SetAmoledDark(val enabled: Boolean) : SettingsEvent
    data class SetLockApp(val lockApp: Boolean) : SettingsEvent
    data class SetShowNotifications(val showNotifications: Boolean) : SettingsEvent
    data class SetHideCurrentBalance(val hideCurrentBalance: Boolean) : SettingsEvent
    data class SetHideIncome(val hideIncome: Boolean) : SettingsEvent
    data class SetTransfersAsIncomeExpense(val treatTransfersAsIncomeExpense: Boolean) :
        SettingsEvent

    data class SetStartDateOfMonth(val startDate: Int) : SettingsEvent
    data object DeleteAllUserData : SettingsEvent
    data object SwitchLanguage : SettingsEvent
}
