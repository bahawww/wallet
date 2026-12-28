package com.ivy.planned.schedules

import androidx.compose.runtime.Composable
import com.ivy.navigation.screenScopedViewModel
import com.ivy.planned.list.AllSchedulesViewModel
import com.ivy.planned.list.SemuaJadwalUi

@Composable
fun AllSchedulesScreenImpl() {
    val viewModel: AllSchedulesViewModel = screenScopedViewModel()
    SemuaJadwalUi(viewModel.uiState(), viewModel::onEvent)
}
