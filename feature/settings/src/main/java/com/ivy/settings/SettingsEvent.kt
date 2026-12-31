package com.ivy.settings

import com.ivy.base.legacy.Theme
import com.ivy.domain.RootScreen

sealed interface SettingsEvent {
    /** The page is shown again. */
    data object Refresh : SettingsEvent
    data class SetCurrency(val newCurrency: String) : SettingsEvent
    data class SetName(val newName: String) : SettingsEvent
    data class SetTheme(val theme: Theme) : SettingsEvent
    data class SetHideCurrentBalance(val hideCurrentBalance: Boolean) : SettingsEvent
    data class SetHideTotalBalance(val hideTotalBalance: Boolean) : SettingsEvent
    data class SetHideAccountBalances(val hideAccountBalances: Boolean) : SettingsEvent
    data class SetStartDateOfMonth(val startDate: Int) : SettingsEvent

    /** [onEmpty] when there is nothing to put in the file. */
    data class ExportToCsv(val root: RootScreen, val onEmpty: () -> Unit) : SettingsEvent
    data class BackupData(val root: RootScreen) : SettingsEvent
    data class RetryExport(val root: RootScreen) : SettingsEvent
    data class ShareExport(val root: RootScreen) : SettingsEvent
    data object CloseExport : SettingsEvent

    data object AskDelete : SettingsEvent
    data object CancelDelete : SettingsEvent

    /** [onDone] is called right after everything is gone. */
    data class DeleteAllUserData(val onDone: () -> Unit) : SettingsEvent
}
