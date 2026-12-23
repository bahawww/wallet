package com.ivy.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ivy.data.model.Category
import com.ivy.legacy.data.model.AccountBalance
import com.ivy.legacy.utils.onScreenStart
import com.ivy.legacy.utils.setStatusBarDarkTextCompat
import com.ivy.navigation.OnboardingScreen
import com.ivy.onboarding.steps.OnboardingAccounts
import com.ivy.onboarding.steps.OnboardingCategories
import com.ivy.onboarding.steps.OnboardingSetCurrency
import com.ivy.onboarding.steps.OnboardingSplashLogin
import com.ivy.onboarding.steps.OnboardingType
import com.ivy.onboarding.viewmodel.OnboardingViewModel
import com.ivy.wallet.domain.data.IvyCurrency
import com.ivy.wallet.domain.deprecated.logic.model.CreateAccountData
import com.ivy.wallet.domain.deprecated.logic.model.CreateCategoryData
import kotlinx.collections.immutable.ImmutableList

private const val LightSurfaceLuminance = 0.5f
private const val SlidePart = 4

@Composable
fun BoxWithConstraintsScope.OnboardingScreen(screen: OnboardingScreen) {
    val model: OnboardingViewModel = viewModel()
    val viewModel = remember { model.apply { reopen() } }

    val state by viewModel.state
    val uiState = viewModel.uiState()

    val isSystemDarkTheme = isSystemInDarkTheme()
    onScreenStart {
        viewModel.start(
            screen = screen,
            isSystemDarkMode = isSystemDarkTheme
        )
    }

    UI(
        onboardingState = state,
        currency = uiState.currency,

        accountSuggestions = uiState.accountSuggestions,
        accounts = uiState.accounts,

        categorySuggestions = uiState.categorySuggestions,
        categories = uiState.categories,

        onEvent = viewModel::onEvent

    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BoxWithConstraintsScope.UI(
    onboardingState: OnboardingState,
    currency: IvyCurrency,

    accountSuggestions: ImmutableList<CreateAccountData>,
    accounts: ImmutableList<AccountBalance>,

    categorySuggestions: ImmutableList<CreateCategoryData>,
    categories: ImmutableList<Category>,

    onEvent: (OnboardingEvent) -> Unit = {}
) {
    StatusBarStyle(onboardingState)

    val motion = MaterialTheme.motionScheme
    AnimatedContent(
        modifier = Modifier.background(MaterialTheme.colorScheme.surface),
        targetState = onboardingState,
        // Splash and login are one screen, so the logo stays
        contentKey = { if (it == OnboardingState.SPLASH) OnboardingState.LOGIN else it },
        transitionSpec = {
            val direction = if (targetState > initialState) 1 else -1
            val enter = slideInHorizontally(motion.defaultSpatialSpec()) { direction * it / SlidePart } +
                fadeIn(motion.defaultEffectsSpec())
            enter.togetherWith(
                    slideOutHorizontally(motion.defaultSpatialSpec()) { -direction * it / SlidePart } +
                        fadeOut(motion.fastEffectsSpec())
                )
        },
        label = "Onboarding step"
    ) { step ->
        when (step) {
            OnboardingState.SPLASH, OnboardingState.LOGIN -> {
                OnboardingSplashLogin(
                    onboardingState = step,
                    onSkip = { onEvent(OnboardingEvent.LoginOfflineAccount) }
                )
            }

            OnboardingState.CHOOSE_PATH -> {
                OnboardingType(
                    onStartImport = { onEvent(OnboardingEvent.StartImport) },
                    onStartFresh = { onEvent(OnboardingEvent.StartFresh) }
                )
            }

            OnboardingState.CURRENCY -> {
                OnboardingSetCurrency(
                    preselectedCurrency = currency,
                    onSetCurrency = { onEvent(OnboardingEvent.SetBaseCurrency(it)) }
                )
            }

            OnboardingState.ACCOUNTS -> {
                OnboardingAccounts(
                    baseCurrency = currency.code,
                    suggestions = accountSuggestions,
                    accounts = accounts,

                    onCreateAccount = { onEvent(OnboardingEvent.CreateAccount(it)) },
                    onEditAccount = { account, newBalance ->
                        onEvent(
                            OnboardingEvent.EditAccount(
                                account,
                                newBalance
                            )
                        )
                    },

                    onDoneClick = { onEvent(OnboardingEvent.OnAddAccountsDone) },
                    onSkip = { onEvent(OnboardingEvent.OnAddAccountsSkip) }
                )
            }

            OnboardingState.CATEGORIES -> {
                OnboardingCategories(
                    suggestions = categorySuggestions,
                    categories = categories,

                    onCreateCategory = { onEvent(OnboardingEvent.CreateCategory(it)) },
                    onEditCategory = { onEvent(OnboardingEvent.EditCategory(it)) },

                    onDoneClick = { onEvent(OnboardingEvent.OnAddCategoriesDone) },
                    onSkip = { onEvent(OnboardingEvent.OnAddCategoriesSkip) }
                )
            }
        }
    }
}

/** The hero of the first screen needs light status bar icons. */
@Composable
private fun StatusBarStyle(state: OnboardingState) {
    val view = LocalView.current
    val lightTheme = MaterialTheme.colorScheme.surface.luminance() > LightSurfaceLuminance
    val onHero = state == OnboardingState.SPLASH || state == OnboardingState.LOGIN
    DisposableEffect(view, lightTheme, onHero) {
        setStatusBarDarkTextCompat(view = view, darkText = lightTheme && !onHero)
        onDispose { setStatusBarDarkTextCompat(view = view, darkText = lightTheme) }
    }
}
