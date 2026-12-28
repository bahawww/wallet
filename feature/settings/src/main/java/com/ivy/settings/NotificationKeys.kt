package com.ivy.settings

import com.ivy.base.legacy.SharedPrefs
import com.ivy.legacy.ui.kit.NotificationKind

/** Where the switch of each kind is stored. */
internal val NotificationKind.prefsKey: String
    get() = when (this) {
        NotificationKind.Daily -> SharedPrefs.NOTIF_DAILY
        NotificationKind.Bills -> SharedPrefs.NOTIF_BILLS
        NotificationKind.Budget -> SharedPrefs.NOTIF_BUDGET
        NotificationKind.Backup -> SharedPrefs.NOTIF_BACKUP
    }
