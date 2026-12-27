package com.ivy.legacy

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.legacy.Theme
import com.ivy.base.legacy.appContext
import com.ivy.base.model.TransactionType
import com.ivy.data.DataObserver
import com.ivy.data.db.dao.fake.FakeSavingsGoalDao
import com.ivy.data.db.dao.fake.FakeTransactionTemplateDao
import com.ivy.data.db.entity.SavingsGoalEntity
import com.ivy.data.db.entity.TransactionTemplateEntity
import com.ivy.data.repository.AccountRepository
import com.ivy.legacy.backup.AutoBackup
import com.ivy.wallet.android.notification.NotificationService
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerifyOrder
import io.mockk.mockk
import io.mockk.verify
import java.util.UUID
import kotlinx.coroutines.test.runTest
import org.junit.Test

class LogoutLogicTest {
    // The context reads the month names when it is created
    private val ivyContext = run {
        appContext = mockk(relaxed = true)
        IvyWalletCtx()
    }
    private val goals = FakeSavingsGoalDao()
    private val templates = FakeTransactionTemplateDao()
    private val notificationService = mockk<NotificationService>(relaxed = true)
    private val autoBackup = mockk<AutoBackup>(relaxed = true)
    private val accountRepository = mockk<AccountRepository>(relaxed = true)
    private val sharedPrefs = mockk<SharedPrefs>(relaxed = true)
    private val dataStore = mockk<DataStore<Preferences>> {
        coEvery { updateData(any()) } returns mockk()
    }

    @Suppress("DEPRECATION")
    private val logoutLogic = LogoutLogic(
        sharedPrefs = sharedPrefs,
        ivyContext = ivyContext,
        navigation = mockk(relaxed = true),
        dataObserver = DataObserver(),
        dataStore = dataStore,
        accountRepository = accountRepository,
        transactionRepository = mockk(relaxed = true),
        categoryRepository = mockk(relaxed = true),
        tagRepository = mockk(relaxed = true),
        userDao = mockk(relaxed = true),
        writeSettingsDao = mockk(relaxed = true),
        writePlannedPaymentRuleDao = mockk(relaxed = true),
        writeBudgetDao = mockk(relaxed = true),
        writeSavingsGoalDao = goals,
        writeTransactionTemplateDao = templates,
        writeLoanDao = mockk(relaxed = true),
        writeLoanRecordDao = mockk(relaxed = true),
        exchangeRatesRepository = mockk(relaxed = true),
        notificationService = notificationService,
        autoBackup = autoBackup,
    )

    @Test
    fun `deleting all data cancels the notifications`() = runTest {
        logoutLogic.logout()

        verify { notificationService.dismissAll() }
    }

    @Test
    fun `deleting all data turns AMOLED off and forgets the theme`() = runTest {
        ivyContext.switchTheme(Theme.DARK)
        ivyContext.switchAmoledDark(true)

        logoutLogic.logout()

        ivyContext.theme shouldBe Theme.AUTO
        ivyContext.amoledDark shouldBe false
    }

    @Test
    fun `the automatic backup is off before the data is deleted`() = runTest {
        logoutLogic.logout()

        coVerifyOrder {
            autoBackup.turnOff()
            accountRepository.deleteAll()
            sharedPrefs.removeAll()
        }
    }

    @Test
    fun `after deleting all data there are no settings of 2_0 to move`() = runTest {
        logoutLogic.logout()

        coVerifyOrder {
            sharedPrefs.removeAll()
            sharedPrefs.putBoolean(SharedPrefs.WALLET3_READY, true)
        }
    }

    @Test
    fun `delete all data leaves no savings goal and no template`() = runTest {
        goals.save(SavingsGoalEntity("Holiday", 1_000.0, null, UUID.randomUUID()))
        templates.save(
            TransactionTemplateEntity(
                type = TransactionType.EXPENSE,
                amount = 18_000.0,
                accountId = UUID.randomUUID(),
                id = UUID.randomUUID(),
            )
        )

        logoutLogic.logout()

        goals.findAll().shouldBeEmpty()
        templates.findAll().shouldBeEmpty()
    }
}
