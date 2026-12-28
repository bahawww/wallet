package com.ivy.loans.edit

import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.legacy.Theme
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.db.entity.SettingsEntity
import com.ivy.domain.usecase.loan.LoanSideStore
import com.ivy.legacy.datamodel.Account
import com.ivy.ui.testing.runAsyncTest
import com.ivy.wallet.domain.action.account.AccountsAct
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.collections.immutable.persistentListOf
import org.junit.Before
import org.junit.Test
import java.util.UUID
import kotlin.time.Duration.Companion.seconds

class EditLoanViewModelTest {
    private val dollar = Account(name = "Dollar", color = 0, currency = "USD")
    private val euro = Account(name = "Euro", color = 0, currency = "EUR")
    private val sharedPrefs = mockk<SharedPrefs>()
    private lateinit var viewModel: EditLoanViewModel

    @Before
    fun setup() {
        val settingsDao = mockk<SettingsDao>()
        coEvery { settingsDao.findFirst() } returns SettingsEntity(Theme.AUTO, "USD", 0.0, "")
        val accountsAct = mockk<AccountsAct>()
        coEvery { accountsAct(Unit) } returns persistentListOf(dollar, euro)
        viewModel = EditLoanViewModel(
            accountsAct = accountsAct,
            settingsDao = settingsDao,
            sharedPrefs = sharedPrefs,
            saveLoan = mockk(),
            sideStore = LoanSideStore(),
        )
    }

    @Test
    fun `the first account is selected when the last used one was deleted`() {
        every { sharedPrefs.getString(any(), any()) } returns UUID.randomUUID().toString()
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().defaultAccountId shouldBe dollar.id }
        }
    }

    @Test
    fun `the new loan form knows the base currency apart from the account currency`() {
        every { sharedPrefs.getString(any(), any()) } returns euro.id.toString()
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) {
                state().defaultAccountId shouldBe euro.id
                state().currency shouldBe "USD"
                state().accounts.first { it.id == euro.id }.currency shouldBe "EUR"
            }
        }
    }
}
