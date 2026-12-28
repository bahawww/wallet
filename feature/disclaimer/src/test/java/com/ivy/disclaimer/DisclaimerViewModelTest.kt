package com.ivy.disclaimer

import com.ivy.data.repository.LegalRepository
import com.ivy.navigation.AfterAgree
import com.ivy.navigation.MainScreen
import com.ivy.navigation.Navigation
import com.ivy.navigation.OnboardingScreen
import com.ivy.wallet.domain.deprecated.logic.PreloadDataLogic
import io.kotest.matchers.shouldBe
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DisclaimerViewModelTest {
    private val navigation = Navigation()
    private val legalRepo = mockk<LegalRepository>(relaxed = true)
    private val preload = mockk<PreloadDataLogic>(relaxed = true)
    private lateinit var viewModel: DisclaimerViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        viewModel = DisclaimerViewModel(navigation, legalRepo, preload)
        navigation.navigateTo(OnboardingScreen())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `agreeing after Mulai starts with an empty Beranda`() {
        viewModel.onEvent(DisclaimerViewEvent.OnAgreeClick(AfterAgree.Start))

        coVerify { legalRepo.setDisclaimerAccepted(true) }
        coVerify { preload.startEmpty() }
        navigation.currentScreen shouldBe MainScreen
    }

    @Test
    fun `closing the terms of Lihat intro writes nothing`() {
        viewModel.onEvent(DisclaimerViewEvent.OnAgreeClick(AfterAgree.ViewOnly))

        coVerify(exactly = 0) { legalRepo.setDisclaimerAccepted(any()) }
        coVerify(exactly = 0) { preload.ensureSettings() }
    }
}
