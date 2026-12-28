package com.ivy.wallet

import android.content.Context
import android.content.Intent
import com.ivy.base.model.TransactionType
import com.ivy.domain.AppStarter
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject

class IvyAppStarter @Inject constructor(
    @ApplicationContext
    private val context: Context
) : AppStarter {

    override fun getRootIntent(): Intent {
        return Intent(context, RootActivity::class.java)
    }

    override fun defaultStartIntent(): Intent {
        return getRootIntent().apply {
            applyWidgetStartFlags()
        }
    }

    override fun addTransactionStartIntent(type: TransactionType): Intent {
        return getRootIntent().apply {
            // A distinct action per type keeps the widgets' PendingIntents apart,
            // because Intent.filterEquals() ignores extras.
            action = "${context.packageName}.ACTION_ADD_TRANSACTION_${type.name}"
            putExtra(RootViewModel.EXTRA_ADD_TRANSACTION_TYPE, type)
            applyWidgetStartFlags()
        }
    }

    override fun transactionStartIntent(id: UUID): Intent {
        return getRootIntent().apply {
            action = "${context.packageName}.ACTION_OPEN_TRANSACTION_$id"
            putExtra(RootViewModel.EXTRA_TRANSACTION_ID, id.toString())
            applyWidgetStartFlags()
        }
    }

    override fun budgetsStartIntent(): Intent =
        pageStartIntent("ACTION_OPEN_BUDGETS", RootViewModel.EXTRA_OPEN_BUDGETS)

    override fun templatesStartIntent(): Intent =
        pageStartIntent("ACTION_OPEN_TEMPLATES", RootViewModel.EXTRA_OPEN_TEMPLATES)

    override fun autoBackupStartIntent(): Intent =
        pageStartIntent("ACTION_OPEN_AUTO_BACKUP", RootViewModel.EXTRA_OPEN_AUTO_BACKUP)

    override fun plannedStartIntent(): Intent =
        pageStartIntent("ACTION_OPEN_PLANNED", RootViewModel.EXTRA_OPEN_PLANNED)

    private fun pageStartIntent(name: String, extra: String): Intent = getRootIntent().apply {
        // An action of its own, as for the widgets
        action = "${context.packageName}.$name"
        putExtra(extra, true)
        applyWidgetStartFlags()
    }

    private fun Intent.applyWidgetStartFlags() {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
    }
}
