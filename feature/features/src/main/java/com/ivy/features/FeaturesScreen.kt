package com.ivy.features

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ivy.navigation.IvyPreview
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.component.GroupTitle
import com.ivy.ui.component.GroupedSwitchItem
import com.ivy.ui.component.WalletScaffold
import kotlinx.collections.immutable.persistentListOf
import androidx.compose.foundation.layout.padding

@Composable
fun FeaturesScreenImpl(
    viewModel: FeaturesViewModel = screenScopedViewModel()
) {
    FeaturesUi(
        uiState = viewModel.uiState(),
        onEvent = viewModel::onEvent
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FeaturesUi(
    uiState: FeaturesUiState,
    onEvent: (FeaturesUiEvent) -> Unit,
) {
    val nav = navigation()

    WalletScaffold(
        title = stringResource(R.string.features),
        onBack = { nav.back() }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = innerPadding + PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        ) {
            uiState.groups.forEach { group ->
                item { GroupTitle(stringResource(group.title)) }
                itemsIndexed(group.features) { index, feature ->
                    GroupedSwitchItem(
                        modifier = Modifier.padding(bottom = ListItemDefaults.SegmentedGap),
                        index = index,
                        count = group.features.size,
                        checked = feature.enabled,
                        onCheckedChange = {
                            onEvent(FeaturesUiEvent.ToggleFeature(feature.key))
                        },
                        supporting = {
                            Text(text = stringResource(feature.text.description))
                        }
                    ) {
                        Text(
                            text = stringResource(feature.text.name),
                            style = MaterialTheme.typography.bodyLargeEmphasized
                        )
                    }
                }
            }
        }
    }
}

/** For screenshot testing */
@Composable
fun FeaturesScreenUiTest(isDark: Boolean) {
    fun feature(key: String, enabled: Boolean) =
        FeatureViewState(key, featureTexts.getValue(key), enabled)

    IvyPreview(isDark) {
        FeaturesUi(
            uiState = FeaturesUiState(
                persistentListOf(
                    FeatureGroupViewState(
                        R.string.accounts,
                        persistentListOf(
                            feature("compact_account_ui", false),
                            feature("hide_total_balance", true),
                        )
                    ),
                    FeatureGroupViewState(
                        R.string.other,
                        persistentListOf(
                            feature("show_title_suggestions", true),
                            feature("enable_standard_keypad_layout", false),
                            feature("show_account_color", false),
                        )
                    ),
                )
            ),
            onEvent = {}
        )
    }
}
