package com.ivy.legacy.notification

import com.ivy.base.legacy.SharedPrefs

/**
 * Whether the reminders of the switch [key] are on. A worker can run before the app was opened:
 * until the upgrade to 3.0 ran, the one switch of 2.0 stands for all of them.
 */
internal fun SharedPrefs.isNotifying(key: String): Boolean =
    if (getBoolean(SharedPrefs.WALLET3_READY, false)) {
        getBoolean(key, false)
    } else {
        getBoolean(SharedPrefs.SHOW_NOTIFICATIONS, true)
    }
