package com.ivy.wallet

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.os.Build
import android.service.quicksettings.TileService
import com.ivy.base.model.TransactionType
import com.ivy.domain.AppStarter
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class PaymentTileService : TileService() {
    @Inject
    lateinit var appStarter: AppStarter

    override fun onClick() {
        super.onClick()

        startRootActivity()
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
