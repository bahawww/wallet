package com.ivy.templates

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.ivy.navigation.EditTemplateScreen
import com.ivy.navigation.navigation
import com.ivy.ui.R
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitPage

/** Only its title until the page of 3.0 is there. */
@Composable
fun EditTemplateScreenImpl(screen: EditTemplateScreen) {
    val nav = navigation()
    val title = if (screen.templateId == null) {
        R.string.k3_common_new_template
    } else {
        R.string.k3_template_edit
    }
    KitPage(bar = { KitBar(title = stringResource(title), onBack = { nav.back() }) }) {}
}
