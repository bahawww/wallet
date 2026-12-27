package com.ivy.onboarding

import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.legacy.Theme
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.db.dao.write.WriteSettingsDao
import com.ivy.data.db.entity.SettingsEntity
import com.ivy.navigation.MainScreen
import com.ivy.navigation.Navigation
import com.ivy.navigation.OnboardingScreen
import com.ivy.onboarding.viewmodel.OnboardingViewModel
import com.ivy.ui.testing.runAsyncTest
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.mockk
import io.mockk.verify
import java.util.Locale
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingRestoreTest {
    @Volatile
    private var settings = emptyList<SettingsEntity>()
    private val nav = Navigation()
    private val sharedPrefs = mockk<SharedPrefs>(relaxed = true)
    private lateinit var viewModel: OnboardingViewModel

    @Before
    fun setup() {
        Locale.setDefault(Locale.US)
        Dispatchers.setMain(Dispatchers.Unconfined)
        val settingsDao = mockk<SettingsDao>()
        coEvery { settingsDao.findAll() } answers { settings }
        val settingsWriter = mockk<WriteSettingsDao>()
        coEvery { settingsWriter.save(any()) } answers { settings = listOf(firstArg()) }
        viewModel = OnboardingViewModel(
            nav = nav,
            settingsDao = settingsDao,
            accountLogic = mockk(),
            categoryCreator = mockk(),
            categoryRepository = mockk(),
            accountCreator = mockk(),
            accountsAct = mockk(),
            syncExchangeRatesUseCase = mockk(relaxed = true),
            settingsWriter = settingsWriter,
            sharedPrefs = sharedPrefs,
            transactionReminderLogic = mockk(relaxed = true),
            preloadDataLogic = mockk(),
        )
        nav.navigateTo(OnboardingScreen())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `a restored backup opens the main screen`(): Unit = runBlocking {
        startOnboarding()
        settings = listOf(backupSettings("IDR"))

        viewModel.importFinished(success = true)

        eventually(5.seconds) { nav.currentScreen shouldBe MainScreen }
        verify { sharedPrefs.putBoolean(SharedPrefs.ONBOARDING_COMPLETED, true) }
        settings.single().currency shouldBe "IDR"
    }

    @Test
    fun `an imported CSV file still asks for the currency`(): Unit = runBlocking {
        startOnboarding()

        viewModel.importFinished(success = true)

        eventually(5.seconds) { viewModel.state.value shouldBe OnboardingState.CURRENCY }
        nav.currentScreen shouldBe OnboardingScreen()
    }

    @Test
    fun `the chosen currency stays when the screen starts again`() {
        viewModel.runAsyncTest { state ->
            startOnboarding()
            settings = listOf(settings.single().copy(currency = "EUR"))

            viewModel.start(OnboardingScreen(), isSystemDarkMode = false)

            eventually(5.seconds) { state().currency.code shouldBe "EUR" }
        }
    }

    private suspend fun startOnboarding() {
        viewModel.start(OnboardingScreen(), isSystemDarkMode = false)
        eventually(5.seconds) { viewModel.state.value shouldBe OnboardingState.LOGIN }
    }

    private fun backupSettings(currency: String) = SettingsEntity(
        theme = Theme.DARK,
        currency = currency,
        bufferAmount = 0.0,
        name = "",
    )
}
