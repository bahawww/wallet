package com.ivy.settings

import androidx.annotation.PluralsRes
import androidx.compose.runtime.Immutable
import com.ivy.base.legacy.Theme
import com.ivy.legacy.ui.kit.NotificationKind
import com.ivy.ui.R
import com.ivy.ui.kit.model.FileJob
import kotlinx.collections.immutable.ImmutableSet
import java.time.LocalDate

/** Null = not read yet: the row shows no value then. */
@Immutable
data class SettingsState(
    val theme: Theme?,
    val name: String?,
    val currencyCode: String?,
    val startDay: Int?,
    /** The kinds of notification that are switched on in the app, whatever the phone allows. */
    val notifyingKinds: ImmutableSet<NotificationKind>?,
    val lockApp: Boolean?,
    val hideBalance: Boolean,
    val hideTotalBalance: Boolean,
    val hideAccountBalances: Boolean,
    val backup: BackupValue?,
    val autoBackup: AutoBackupValue,
    /** Not null while "Hapus semua data?" is open. */
    val deletion: DeletePrompt?,
    val isDeleting: Boolean,
    val export: FileJob?,
)

@Immutable
sealed interface BackupValue {
    data object Never : BackupValue

    /** A backup of 2.0, which did not keep its time. */
    data object NoTime : BackupValue

    data class At(val date: LocalDate) : BackupValue
}

enum class AutoBackupValue { Off, Daily, Weekly, Failed, FolderLost }

/** What the popup names first, in this order. */
enum class DeletedThing(@PluralsRes val count: Int) {
    Transactions(R.plurals.k3_common_count_transactions),
    Subscriptions(R.plurals.k3_common_count_subscriptions),
    Budgets(R.plurals.k3_settings_count_budgets),
    Goals(R.plurals.k3_common_count_goals),
    Debts(R.plurals.k3_settings_count_debts),
    Accounts(R.plurals.k3_settings_count_accounts),
}

/** [thing] null = there is no data at all. */
data class DeletePrompt(
    val thing: DeletedThing?,
    val count: Int,
    val hasBackup: Boolean,
)
