package com.ivy.domain.usecase.upgrade

import com.ivy.base.legacy.SharedPrefs
import com.ivy.domain.features.Features
import com.ivy.domain.usecase.prefs
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coJustRun
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test

class UpgradeToWallet3Test {
    private val preferences = mutableMapOf<String, Any?>()
    private var hideTotal = false
    private var ascending = false
    private val features = mockk<Features> {
        coJustRun { hideTotalBalance.set(any(), any()) }
        coEvery { hideTotalBalance.isEnabled(any()) } answers { hideTotal }
        coEvery { sortCategoriesAscending.isEnabled(any()) } answers { ascending }
    }
    private val upgrade = UpgradeToWallet3(prefs(preferences), features, mockk())

    private val switches = listOf(
        SharedPrefs.NOTIF_DAILY,
        SharedPrefs.NOTIF_BILLS,
        SharedPrefs.NOTIF_BUDGET,
        SharedPrefs.NOTIF_BACKUP,
    )

    @Test
    fun `the settings of 2_0 are moved`() = runTest {
        preferences[SharedPrefs.ONBOARDING_COMPLETED] = true
        preferences[SharedPrefs.AUTO_BACKUP_LAST_SUCCESS] = 123L
        hideTotal = true
        ascending = true

        upgrade()

        switches.map { preferences[it] } shouldBe List(4) { true }
        preferences[SharedPrefs.SHOW_NOTIFICATIONS] shouldBe true
        preferences[SharedPrefs.HIDE_CURRENT_BALANCE] shouldBe true
        preferences[SharedPrefs.LAST_BACKUP_AT] shouldBe 123L
        preferences[SharedPrefs.CATEGORY_SORT_ORDER] shouldBe 3
        preferences[SharedPrefs.WALLET3_READY] shouldBe true
    }

    @Test
    fun `a new installation starts without notifications`() = runTest {
        upgrade()

        switches.map { preferences[it] } shouldBe List(4) { false }
        preferences[SharedPrefs.SHOW_NOTIFICATIONS] shouldBe false
        preferences.keys shouldBe (switches + SharedPrefs.SHOW_NOTIFICATIONS + SharedPrefs.WALLET3_READY)
            .toSet()
    }

    @Test
    fun `it runs once`() = runTest {
        preferences[SharedPrefs.ONBOARDING_COMPLETED] = true
        preferences[SharedPrefs.SHOW_NOTIFICATIONS] = false
        preferences[SharedPrefs.CATEGORY_SORT_ORDER] = 1
        upgrade()
        val once = preferences.toMap()
        preferences[SharedPrefs.NOTIF_DAILY] = true

        upgrade()

        once[SharedPrefs.NOTIF_DAILY] shouldBe false
        once[SharedPrefs.CATEGORY_SORT_ORDER] shouldBe 2
        preferences[SharedPrefs.NOTIF_DAILY] shouldBe true
    }

    @Test
    fun `an order that was chosen stays`() = runTest {
        preferences[SharedPrefs.CATEGORY_SORT_ORDER] = 0
        ascending = true

        upgrade()

        preferences[SharedPrefs.CATEGORY_SORT_ORDER] shouldBe 0
    }
}
