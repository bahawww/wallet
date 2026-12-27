package com.ivy.budgets

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.ivy.navigation.BudgetDetailsScreen
import com.ivy.navigation.navigation
import com.ivy.ui.R
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitPage

/** Only its title until the page of 3.0 is there. */
@Composable
@Suppress("UnusedParameter")
fun BudgetDetailsScreenImpl(screen: BudgetDetailsScreen) {
    val nav = navigation()
    val title = R.string.k3_common_budget
    KitPage(bar = { KitBar(title = stringResource(title), onBack = { nav.back() }) }) {}
}
