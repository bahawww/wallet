package com.ivy.base.legacy

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import javax.inject.Inject

@Deprecated("Use IvyWalletDataStore instead.")
class SharedPrefs @Inject constructor(
    @ApplicationContext
    appContext: Context
) {
    companion object {
        private const val PREFS_FILENAME = "ivy_wallet_prefs"

        const val ONBOARDING_COMPLETED = "onboarding_completed"

        // -------------------------------------- UX ------------------------------------------------
        const val LAST_SELECTED_ACCOUNT_ID = "last_selected_account_id"
        // -------------------------------------- UX ------------------------------------------------

        // ----------------------------- App Settings -----------------------------------------------
        const val APP_LOCK_ENABLED = "lock_app"
        const val START_DATE_OF_MONTH = "start_date_of_month"
        const val SHOW_NOTIFICATIONS = "show_notifications"
        const val AMOLED_DARK_MODE = "amoled_dark_mode"
        const val HIDE_CURRENT_BALANCE = "hide_current_balance"
        const val HIDE_TOTAL_BALANCE = "hide_total_balance"
        const val HIDE_ACCOUNT_BALANCES = "hide_account_balances"

        /** Legacy key kept so old backups/prefs are never deleted; no longer used. */
        const val HIDE_INCOME = "hide_income"
        const val TRANSFERS_AS_INCOME_EXPENSE = "transfers_as_inc_exp"

        /** What comes into an account counts as its income, until somebody turns that off. */
        const val TRANSFERS_AS_INCOME_EXPENSE_DEFAULT = true
        // ----------------------------- App Settings -----------------------------------------------

        // -------------------------------- Customer Journey ----------------------------------------
        const val _CARD_DISMISSED = "_cj_dismissed"
        // -------------------------------- Customer Journey ----------------------------------------

        // ----------------------------- Others -----------------------------------------------
        const val CATEGORY_SORT_ORDER = "categorySortOrder"
        const val DATA_BACKUP_COMPLETED = "data_backup_completed"
        const val BUDGET_ALERTS_SEEN = "budget_alerts_seen"
        const val TEMPLATES_WIDGET_RECORDED = "templates_widget_recorded"

        // The folder belongs to this phone: never put it into a backup. It is set while the
        // automatic backup is on.
        const val AUTO_BACKUP_FOLDER = "auto_backup_folder"
        const val AUTO_BACKUP_FOLDER_NAME = "auto_backup_folder_name"
        const val AUTO_BACKUP_SINCE = "auto_backup_since"
        const val AUTO_BACKUP_FREQUENCY = "auto_backup_frequency"
        const val AUTO_BACKUP_LAST_SUCCESS = "auto_backup_last_success"
        const val AUTO_BACKUP_LAST_RESULT = "auto_backup_last_result"
        const val AUTO_BACKUP_FAILURE_ANNOUNCED = "auto_backup_failure_announced"

        // ----------------------------- Wallet 3.0 -------------------------------------------
        const val WALLET3_READY = "wallet3_ready"
        const val ACCOUNTS_OWN_ORDER = "accounts_own_order"
        const val ACCOUNTS_WITHOUT_BALANCE = "accounts_without_balance"
        const val ACCOUNTS_LAST_ORDER = "accounts_last_order"

        /** The account's id follows. Only there when somebody picked the icon. */
        const val ACCOUNT_TYPE_PREFIX = "account_type_"
        const val INTRO_PICK_PENDING = "intro_pick_pending"
        const val RECENT_SEARCHES = "recent_searches"
        const val NOTIF_DAILY = "notif_daily"
        const val NOTIF_BILLS = "notif_bills"
        const val NOTIF_BUDGET = "notif_budget"
        const val NOTIF_BACKUP = "notif_backup"

        /** Minutes since midnight. */
        const val NOTIF_DAILY_MINUTE = "notif_daily_minute"
        const val NOTIF_DAILY_MINUTE_DEFAULT = 1200
        const val NOTIF_ASKED = "notif_asked"
        const val RATES_LIST = "rates_list"
        const val RATES_SELECTED = "rates_selected"
        const val RATES_DATE = "rates_date"
        const val LAST_BACKUP_AT = "last_backup_at"
        const val APP_LOCK_PIN = "app_lock_pin"
        const val APP_LOCK_BIOMETRIC = "app_lock_biometric"
        const val APP_LOCK_AFTER_SECONDS = "app_lock_after_seconds"
        const val APP_LOCK_AFTER_SECONDS_DEFAULT = 60
        const val APP_LOCK_WRONG_COUNT = "app_lock_wrong_count"
        const val APP_LOCK_WAIT_UNTIL = "app_lock_wait_until"
        const val APP_LOCK_BOOT = "app_lock_boot"
    }

    private val preferences = appContext.getSharedPreferences(PREFS_FILENAME, Context.MODE_PRIVATE)

    fun has(key: String): Boolean {
        return preferences.contains(key)
    }

    val all: Map<String, *>
        get() = preferences.all

    fun putInt(key: String, value: Int) {
        val editor = preferences.edit()
        editor.putInt(key, value)
        editor.apply()
    }

    fun putFloat(key: String, value: Float) {
        val editor = preferences.edit()
        editor.putFloat(key, value)
        editor.apply()
    }

    fun putDouble(key: String, value: Double) {
        val editor = preferences.edit()
        editor.putFloat(key, value.toFloat())
        editor.apply()
    }

    fun putLong(key: String, value: Long) {
        val editor = preferences.edit()
        editor.putLong(key, value)
        editor.apply()
    }

    fun putString(key: String, value: String?) {
        val editor = preferences.edit()
        editor.putString(key, value)
        editor.apply()
    }

    fun putBoolean(key: String, value: Boolean) {
        val editor = preferences.edit()
        editor.putBoolean(key, value)
        editor.apply()
    }

    fun getLong(key: String, defValue: Long): Long {
        return preferences.getLong(key, defValue)
    }

    fun getInt(key: String, defValue: Int): Int {
        return preferences.getInt(key, defValue)
    }

    fun getFloat(key: String, defValue: Float): Float {
        return preferences.getFloat(key, defValue)
    }

    fun getBoolean(key: String, defValue: Boolean): Boolean {
        return preferences.getBoolean(key, defValue)
    }

    /** The value now, then every change of it. */
    fun flow(key: String, default: Boolean): Flow<Boolean> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, changed ->
            // Null after everything was removed
            if (changed == key || changed == null) trySend(getBoolean(key, default))
        }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        trySend(getBoolean(key, default))
        awaitClose { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }.conflate().distinctUntilChanged()

    fun getString(key: String): String {
        return preferences.getString(key, null)
            ?: throw IllegalStateException("SharePrefs key '$key' cannot be null")
    }

    fun getString(key: String, defValue: String?): String? {
        return preferences.getString(key, defValue)
    }

    fun remove(key: String) {
        preferences.edit().remove(key).apply()
    }

    fun removeAll() {
        preferences.edit().clear().apply()
    }
}
