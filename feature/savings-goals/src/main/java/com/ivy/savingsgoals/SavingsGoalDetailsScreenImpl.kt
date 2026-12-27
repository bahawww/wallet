package com.ivy.savingsgoals

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.ivy.navigation.SavingsGoalDetailsScreen
import com.ivy.navigation.navigation
import com.ivy.ui.R
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitPage

/** Only its title until the page of 3.0 is there. */
@Composable
@Suppress("UnusedParameter")
fun SavingsGoalDetailsScreenImpl(screen: SavingsGoalDetailsScreen) {
    val nav = navigation()
    val title = R.string.k3_common_goals
    KitPage(bar = { KitBar(title = stringResource(title), onBack = { nav.back() }) }) {}
}
