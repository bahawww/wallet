package com.ivy.legacy.intro

import android.content.Context
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.legacy.Theme
import com.ivy.data.db.DatabaseTransaction
import com.ivy.data.db.dao.read.AccountDao
import com.ivy.data.db.dao.read.CategoryDao
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.db.dao.write.WriteAccountDao
import com.ivy.data.db.dao.write.WriteCategoryDao
import com.ivy.data.db.dao.write.WriteSettingsDao
import com.ivy.data.db.entity.AccountEntity
import com.ivy.data.db.entity.CategoryEntity
import com.ivy.data.db.entity.SettingsEntity
import com.ivy.data.repository.mapper.AccountMapper
import com.ivy.data.repository.mapper.CategoryMapper
import com.ivy.wallet.domain.deprecated.logic.PreloadDataLogic
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.runBlocking
import org.junit.Test

class PreloadDataLogicTest {
    private val accounts = mutableListOf<AccountEntity>()
    private val categories = mutableListOf<CategoryEntity>()
    private val settings = mutableListOf<SettingsEntity>()
    private val sharedPrefs = mockk<SharedPrefs>(relaxed = true) {
        every { getString(any(), any()) } returns ""
    }

    private val logic = PreloadDataLogic(
        accountRepository = mockk(relaxed = true),
        categoryRepository = mockk(relaxed = true),
        accountDao = mockk<AccountDao> { coEvery { findAll() } answers { accounts.toList() } },
        categoryDao = mockk<CategoryDao> { coEvery { findAll() } answers { categories.toList() } },
        accountWriter = mockk<WriteAccountDao> {
            coEvery { save(any()) } answers { accounts += firstArg<AccountEntity>() }
        },
        categoryWriter = mockk<WriteCategoryDao> {
            coEvery { save(any()) } answers { categories += firstArg<CategoryEntity>() }
        },
        accountMapper = AccountMapper(mockk()),
        categoryMapper = CategoryMapper(),
        settingsDao = mockk<SettingsDao> { coEvery { findAll() } answers { settings.toList() } },
        settingsWriter = mockk<WriteSettingsDao> {
            coEvery { save(any()) } answers { settings += firstArg<SettingsEntity>() }
        },
        databaseTransaction = DatabaseTransaction { it() },
        sharedPrefs = sharedPrefs,
        transactionReminderLogic = mockk(relaxed = true),
        syncExchangeRatesUseCase = mockk(relaxed = true),
        context = mockk<Context> { every { getString(any()) } answers { "name ${firstArg<Int>()}" } },
    )

    @Test
    fun `Mulai makes one account and six categories`(): Unit = runBlocking {
        logic.startEmpty()

        accounts.size shouldBe 1
        categories.map { it.icon }.take(2) shouldBe listOf("kit_cat_makan", "kit_cat_belanja")
        categories.size shouldBe 6
        settings.single().theme shouldBe Theme.AUTO
        verify { sharedPrefs.putString(SharedPrefs.ACCOUNTS_WITHOUT_BALANCE, accounts.single().id.toString()) }
        verify { sharedPrefs.putBoolean(SharedPrefs.INTRO_PICK_PENDING, true) }
        verify { sharedPrefs.putBoolean(SharedPrefs.ONBOARDING_COMPLETED, true) }
    }

    @Test
    fun `Mulai leaves data that is there as it is`(): Unit = runBlocking {
        accounts += mockk<AccountEntity>()
        categories += mockk<CategoryEntity>()
        settings += SettingsEntity(theme = Theme.DARK, currency = "EUR", bufferAmount = 0.0, name = "a")

        logic.startEmpty()

        accounts.size shouldBe 1
        categories.size shouldBe 1
        settings.single().currency shouldBe "EUR"
        verify(exactly = 0) { sharedPrefs.putString(any(), any()) }
    }

    @Test
    fun `an import ends the intro without the pick row`() {
        logic.finishImport()

        verify { sharedPrefs.putBoolean(SharedPrefs.ONBOARDING_COMPLETED, true) }
        verify(exactly = 0) { sharedPrefs.putBoolean(SharedPrefs.INTRO_PICK_PENDING, any()) }
        coVerify(exactly = 0) { sharedPrefs.putString(any(), any()) }
    }
}
