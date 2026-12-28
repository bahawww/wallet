package com.ivy.domain

import android.content.Intent
import com.ivy.base.model.TransactionType
import java.util.UUID

/**
 * A component used to start the **RootActivity** without knowing about it.
 */
interface AppStarter {
    fun getRootIntent(): Intent
    fun defaultStartIntent(): Intent
    fun addTransactionStartIntent(type: TransactionType): Intent
    fun transactionStartIntent(id: UUID): Intent
    fun budgetsStartIntent(): Intent
    fun templatesStartIntent(): Intent
    fun autoBackupStartIntent(): Intent
    fun plannedStartIntent(): Intent
}
