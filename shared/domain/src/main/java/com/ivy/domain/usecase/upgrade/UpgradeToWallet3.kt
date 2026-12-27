package com.ivy.domain.usecase.upgrade

import android.content.Context
import com.ivy.base.legacy.SharedPrefs
import com.ivy.domain.features.Features
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/**
 * Moves the settings of version 2.0 to those of 3.0, once. Call when the app opens, before the first
 * screen. Running it again after a stop in between ends in the same settings.
 */
class UpgradeToWallet3 @Inject constructor(
    private val sharedPrefs: SharedPrefs,
    private val features: Features,
    @ApplicationContext
    private val context: Context,
) {
    suspend operator fun invoke() {
        if (sharedPrefs.getBoolean(SharedPrefs.WALLET3_READY, false)) return
        splitNotifications()
        mergeHideBalance()
        keepLastBackup()
        keepCategoryOrder()
        sharedPrefs.putBoolean(SharedPrefs.WALLET3_READY, true)
    }

    /** One switch becomes four. A new installation starts with all of them off. */
    private fun splitNotifications() {
        val on = sharedPrefs.has(SharedPrefs.ONBOARDING_COMPLETED) &&
            sharedPrefs.getBoolean(SharedPrefs.SHOW_NOTIFICATIONS, true)
        listOf(
            SharedPrefs.NOTIF_DAILY,
            SharedPrefs.NOTIF_BILLS,
            SharedPrefs.NOTIF_BUDGET,
            SharedPrefs.NOTIF_BACKUP,
        ).forEach { sharedPrefs.putBoolean(it, on) }
        sharedPrefs.putBoolean(SharedPrefs.SHOW_NOTIFICATIONS, on)
    }

    private suspend fun mergeHideBalance() {
        if (!features.hideTotalBalance.isEnabled(context)) return
        sharedPrefs.putBoolean(SharedPrefs.HIDE_CURRENT_BALANCE, true)
        features.hideTotalBalance.set(context, false)
    }

    private fun keepLastBackup() {
        if (!sharedPrefs.has(SharedPrefs.AUTO_BACKUP_LAST_SUCCESS)) return
        sharedPrefs.putLong(
            SharedPrefs.LAST_BACKUP_AT,
            sharedPrefs.getLong(SharedPrefs.AUTO_BACKUP_LAST_SUCCESS, 0),
        )
    }

    /** The numbers of SortOrder, which domain does not see. */
    private suspend fun keepCategoryOrder() {
        if (!sharedPrefs.has(SharedPrefs.CATEGORY_SORT_ORDER)) {
            if (features.sortCategoriesAscending.isEnabled(context)) {
                sharedPrefs.putInt(SharedPrefs.CATEGORY_SORT_ORDER, SortAlphabetical)
            }
        } else if (sharedPrefs.getInt(SharedPrefs.CATEGORY_SORT_ORDER, 0) == SortBalanceAmount) {
            sharedPrefs.putInt(SharedPrefs.CATEGORY_SORT_ORDER, SortExpenses)
        }
    }

    private companion object {
        const val SortBalanceAmount = 1
        const val SortExpenses = 2
        const val SortAlphabetical = 3
    }
}
