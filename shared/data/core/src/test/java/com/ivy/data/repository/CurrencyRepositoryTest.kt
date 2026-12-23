package com.ivy.data.repository

import com.ivy.base.TestDispatchersProvider
import com.ivy.base.legacy.Theme
import com.ivy.data.db.dao.fake.FakeSettingsDao
import com.ivy.data.db.entity.SettingsEntity
import com.ivy.data.model.primitive.AssetCode
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.Test

class CurrencyRepositoryTest {
    @Test
    fun `the base currency is the one of the settings also after a restore`() = runTest {
        val settingsDao = FakeSettingsDao()
        val repository = CurrencyRepository(settingsDao, settingsDao, TestDispatchersProvider)
        repository.setBaseBaseCurrency(AssetCode.unsafe("USD"))

        settingsDao.deleteAll()
        settingsDao.save(SettingsEntity(Theme.AUTO, "EUR", 0.0, ""))

        repository.getBaseCurrency() shouldBe AssetCode.unsafe("EUR")
    }
}
