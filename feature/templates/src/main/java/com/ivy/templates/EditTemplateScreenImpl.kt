package com.ivy.templates

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.ivy.navigation.EditTemplateScreen
import com.ivy.navigation.Picked
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel

@Composable
fun EditTemplateScreenImpl(screen: EditTemplateScreen) {
    val viewModel: EditTemplateViewModel = screenScopedViewModel()
    val nav = navigation()
    // What a form that was opened from a sheet gives back
    var picked by remember { mutableStateOf<Picked?>(null) }
    LaunchedEffect(screen) {
        (nav.takeResult() as? Picked)?.let { picked = it }
        viewModel.onEvent(EditTemplateEvent.Load(screen.templateId, screen.fromTransactionId))
    }
    EditTemplatePage(
        state = viewModel.uiState(),
        isNew = screen.templateId == null,
        picked = picked,
        onPick = { picked = null },
        onEvent = viewModel::onEvent,
        onBack = { nav.back() },
        onOpen = nav::navigateTo
    )
}
