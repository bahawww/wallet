package com.ivy.wallet

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.ivy.base.model.TransactionType
import com.ivy.domain.AppStarter
import com.ivy.ui.R
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class PaymentTileService : TileService() {
    @Inject
    lateinit var appStarter: AppStarter

    /** A button and not a switch: it is never shown as on. */
    override fun onStartListening() {
        super.onStartListening()

        val tile = qsTile ?: return
        tile.label = getString(R.string.k3_common_add_expense)
        tile.icon = Icon.createWithResource(this, R.drawable.kit_notification)
        tile.state = Tile.STATE_INACTIVE
        tile.updateTile()
    }

    override fun onClick() {
        super.onClick()

        if (isLocked) {
            unlockAndRun { startRootActivity() }
        } else {
            startRootActivity()
        }
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun startRootActivity() {
        val intent = appStarter.addTransactionStartIntent(TransactionType.EXPENSE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)
            startActivityAndCollapse(pi)
        } else {
            startActivityAndCollapse(intent)
        }
    }
}
