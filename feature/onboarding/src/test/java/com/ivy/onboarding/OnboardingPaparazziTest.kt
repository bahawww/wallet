package com.ivy.onboarding

import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import app.cash.paparazzi.DeviceConfig
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.base.legacy.Theme
import com.ivy.design.l0_system.Blue
import com.ivy.design.l0_system.Green
import com.ivy.design.l0_system.GreenLight
import com.ivy.design.l0_system.IvyDark
import com.ivy.design.l0_system.Orange
import com.ivy.design.l0_system.Red
import com.ivy.design.l0_system.YellowLight
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.data.model.AccountBalance
import com.ivy.legacy.datamodel.Account
import com.ivy.onboarding.steps.OnboardingAccounts
import com.ivy.onboarding.steps.OnboardingCategories
import com.ivy.onboarding.steps.OnboardingSetCurrency
import com.ivy.onboarding.steps.OnboardingSplashLogin
import com.ivy.onboarding.steps.OnboardingType
import com.ivy.onboarding.steps.SuggestionChips
import com.ivy.ui.testing.PaparazziScreenshotTest
import com.ivy.ui.testing.PaparazziTheme
import com.ivy.wallet.domain.data.IvyCurrency
import com.ivy.wallet.domain.deprecated.logic.model.CreateAccountData
import com.ivy.wallet.domain.deprecated.logic.model.CreateCategoryData
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(TestParameterInjector::class)
class OnboardingPaparazziTest(
    @param:TestParameter
    private val theme: PaparazziTheme,
) : PaparazziScreenshotTest() {

    @Test
    fun splash() = step {
        OnboardingSplashLogin(onboardingState = OnboardingState.LOGIN, onSkip = {})
    }

    @Test
    fun `choose path`() = step {
        OnboardingType(onStartImport = {}, onStartFresh = {})
    }

    @Test
    fun currency() = step {
        OnboardingSetCurrency(
            preselectedCurrency = requireNotNull(IvyCurrency.fromCode("IDR")),
            onSetCurrency = {}
        )
    }

    @Test
    fun accounts() = step {
        OnboardingAccounts(
            baseCurrency = "IDR",
            suggestions = listOf(
                account("Cash", Green, "cash"),
                account("Bank", IvyDark, "bank"),
                account("E-Wallet", Blue, "account")
            ),
            accounts = listOf(
                AccountBalance(
                    account = Account(name = "Bank", color = IvyDark.toArgb(), icon = "bank"),
                    balance = 2_500_000.0
                )
            )
        )
    }

    @Test
    fun categories() = step {
        OnboardingCategories(
            suggestions = categorySuggestions,
            categories = emptyList()
        )
    }

    @Test
    fun `selected categories`() = step {
        SuggestionChips(
            suggestions = categorySuggestions,
            selected = categorySuggestions.take(2),
            onToggle = {},
            onAddNew = {}
        )
    }

    @Test
    fun `splash on a small screen with large text`() {
        smallScreen()
        step { OnboardingSplashLogin(onboardingState = OnboardingState.LOGIN, onSkip = {}) }
    }

    @Test
    fun `choose path on a small screen with large text`() {
        smallScreen()
        step { OnboardingType(onStartImport = {}, onStartFresh = {}) }
    }

    @Test
    fun `categories on a small screen with large text`() {
        smallScreen()
        step { OnboardingCategories(suggestions = categorySuggestions, categories = emptyList()) }
    }

    // 360 dp wide, the narrowest screen that has to work
    private fun smallScreen() {
        paparazzi.unsafeUpdateConfig(
            deviceConfig = DeviceConfig.NEXUS_4.copy(screenWidth = 720, fontScale = 1.3f)
        )
    }

    private val categorySuggestions = listOf(
        CreateCategoryData("Food & Drinks", Green, "fooddrink"),
        CreateCategoryData("Bills & Fees", Red, "bills"),
        CreateCategoryData("Transport", YellowLight, "transport"),
        CreateCategoryData("Groceries", GreenLight, "groceries"),
        CreateCategoryData("Entertainment", Orange, "game"),
        CreateCategoryData("Health", Blue, "health"),
    )

    private fun account(name: String, color: Color, icon: String) = CreateAccountData(
        name = name,
        currency = "IDR",
        color = color,
        icon = icon,
        balance = 0.0
    )

    private fun step(content: @Composable BoxWithConstraintsScope.() -> Unit) = snapshot(theme) {
        IvyWalletPreview(
            theme = if (theme == PaparazziTheme.Dark) Theme.DARK else Theme.LIGHT,
            content = content
        )
    }
}
