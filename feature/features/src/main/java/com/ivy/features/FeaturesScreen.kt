package com.ivy.features

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.kit.component.DayHeader
import com.ivy.ui.kit.component.SwitchRow
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitPage

private val FirstHeaderTop = 8.dp

@Composable
fun FeaturesScreenImpl(
    viewModel: FeaturesViewModel = screenScopedViewModel()
) {
    val nav = navigation()
    FeaturesUi(
        state = viewModel.uiState(),
        onEvent = viewModel::onEvent,
        onBack = { nav.back() },
    )
}

@Composable
internal fun FeaturesUi(
    state: FeaturesUiState,
    onEvent: (FeaturesUiEvent) -> Unit,
    onBack: () -> Unit,
) {
    KitPage(bar = { KitBar(title = stringResource(R.string.k3_settings_features), onBack = onBack) }) {
        FeatureSection.entries.forEach { section ->
            item(key = section.name) {
                val title = stringResource(section.title)
                if (section == FeatureSection.entries.first()) {
                    DayHeader(title, top = FirstHeaderTop)
                } else {
                    DayHeader(title)
                }
            }
            FeatureSwitch.entries.filter { it.section == section }.forEach { switch ->
                item(key = switch.name) {
                    SwitchRow(
                        title = stringResource(switch.label),
                        checked = state.checked[switch] ?: false,
                        onChange = { onEvent(FeaturesUiEvent.Toggle(switch)) },
                    )
                }
            }
        }
    }
}
