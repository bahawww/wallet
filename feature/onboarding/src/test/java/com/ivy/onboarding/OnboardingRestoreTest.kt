package com.ivy.onboarding

import com.ivy.base.legacy.SharedPrefs
import com.ivy.data.repository.LegalRepository
import com.ivy.navigation.AfterAgree
import com.ivy.navigation.DisclaimerScreen
import com.ivy.navigation.ImportScreen
import com.ivy.navigation.IntroStart
import com.ivy.navigation.MainScreen
import com.ivy.navigation.Navigation
import com.ivy.navigation.OnboardingScreen
import com.ivy.onboarding.viewmodel.OnboardingViewModel
import com.ivy.wallet.domain.deprecated.logic.PreloadDataLogic
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingRestoreTest {
    private val nav = Navigation()
    private val store = mockk<IntroStore>(relaxed = true)
    private val preload = mockk<PreloadDataLogic>(relaxed = true)
    private val legalRepo = mockk<LegalRepository>(relaxed = true)
    private val sharedPrefs = mockk<SharedPrefs>(relaxed = true)
    private lateinit var viewModel: OnboardingViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        coEvery { store.currency() } returns "IDR"
        coEvery { legalRepo.isDisclaimerAccepted() } returns false
        viewModel = OnboardingViewModel(nav, store, preload, legalRepo, sharedPrefs)
        nav.navigateTo(OnboardingScreen())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `a restored backup or imported file opens the main screen`() {
        viewModel.importFinished(success = true)

        nav.currentScreen shouldBe MainScreen
        verify { preload.finishImport() }
    }

    @Test
    fun `a failed import stays on its screen`() {
        viewModel.importFinished(success = false)

        nav.currentScreen shouldBe OnboardingScreen()
        verify(exactly = 0) { preload.finishImport() }
    }

    @Test
    fun `Mulai asks to agree first`() {
        viewModel.onEvent(OnboardingEvent.Start)

        nav.currentScreen shouldBe DisclaimerScreen(AfterAgree.Start)
        coVerify(exactly = 0) { preload.startEmpty() }
    }

    @Test
    fun `Mulai after agreeing starts with an empty Beranda`() {
        coEvery { legalRepo.isDisclaimerAccepted() } returns true

        viewModel.onEvent(OnboardingEvent.Start)

        nav.currentScreen shouldBe MainScreen
        coVerify { preload.startEmpty() }
    }

    @Test
    fun `restore after agreeing opens the restore page`() {
        coEvery { legalRepo.isDisclaimerAccepted() } returns true

        viewModel.onEvent(OnboardingEvent.Restore)

        nav.currentScreen shouldBe ImportScreen(launchedFromOnboarding = true, restoreBackup = true)
    }

    @Test
    fun `Lihat intro writes nothing`() {
        val screen = OnboardingScreen(IntroStart.ViewOnly)
        viewModel.start(screen)

        viewModel.onEvent(OnboardingEvent.Continue)

        nav.currentScreen shouldBe DisclaimerScreen(AfterAgree.ViewOnly)
        coVerify(exactly = 0) { preload.ensureSettings() }
        coVerify(exactly = 0) { preload.startEmpty() }
    }

    @Test
    fun `the choices stay when the page starts again`() {
        coEvery { store.accounts("IDR") } returns listOf(account("Cash", isPicked = true))
        viewModel.start(OnboardingScreen(IntroStart.Accounts))
        viewModel.onEvent(OnboardingEvent.ToggleAccount("Cash"))

        viewModel.start(OnboardingScreen(IntroStart.Accounts))
        viewModel.returned(null)

        viewModel.state.accounts.single().isPicked shouldBe false
    }

    @Test
    fun `a used account cannot be taken away`() {
        coEvery { store.accounts("IDR") } returns
            listOf(account("Cash", isPicked = true).copy(isUsed = true))
        viewModel.start(OnboardingScreen(IntroStart.Accounts))

        viewModel.onEvent(OnboardingEvent.ToggleAccount("Cash"))

        viewModel.state.accounts.single().isPicked shouldBe true
    }

    @Test
    fun `Selesai saves once, ends the pick row and opens Beranda`() {
        viewModel.start(OnboardingScreen(IntroStart.Accounts))
        viewModel.onEvent(OnboardingEvent.Next)

        viewModel.onEvent(OnboardingEvent.Done)

        coVerify(exactly = 1) { store.save(any(), any()) }
        verify { sharedPrefs.putBoolean(SharedPrefs.INTRO_PICK_PENDING, false) }
        nav.currentScreen shouldBe MainScreen
    }

    @Test
    fun `a failed Selesai stays and can be tried again`() {
        coEvery { store.save(any(), any()) } throws IllegalStateException()
        viewModel.start(OnboardingScreen(IntroStart.Accounts))
        viewModel.onEvent(OnboardingEvent.Next)

        viewModel.onEvent(OnboardingEvent.Done)

        viewModel.state.failures shouldBe 1
        viewModel.state.step shouldBe OnboardingState.Categories
        verify(exactly = 0) { sharedPrefs.putBoolean(SharedPrefs.INTRO_PICK_PENDING, any()) }
    }

    @Test
    fun `Back from the accounts removes the ones made here`() {
        val made = UUID.randomUUID()
        viewModel.start(OnboardingScreen(IntroStart.Accounts))
        viewModel.returned(com.ivy.navigation.Picked.Account(made))

        viewModel.onEvent(OnboardingEvent.Back)

        coVerify { store.delete(setOf(made)) }
    }

    private fun account(key: String, isPicked: Boolean) = IntroAccount(
        key = key,
        id = UUID.randomUUID(),
        name = key,
        color = 0,
        icon = null,
        currency = "IDR",
        orderNum = 0.0,
        kind = null,
        isPicked = isPicked,
        isNew = false,
        isUsed = false,
        isInTotal = true,
        balance = 0.0,
        typed = null,
        rate = 1.0,
    )

    init {
        every { sharedPrefs.getString(any(), any()) } returns ""
    }
}
