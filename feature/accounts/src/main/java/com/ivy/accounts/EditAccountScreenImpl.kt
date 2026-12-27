package com.ivy.accounts

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.ivy.navigation.EditAccountScreen
import com.ivy.navigation.navigation
import com.ivy.ui.R
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitPage

/** Only its title until the page of 3.0 is there. */
@Composable
fun EditAccountScreenImpl(screen: EditAccountScreen) {
    val nav = navigation()
    val title = if (screen.accountId == null) {
        R.string.k3_common_new_account
    } else {
        R.string.k3_accountedit_title
    }
    KitPage(bar = { KitBar(title = stringResource(title), onBack = { nav.back() }) }) {}
}
