package com.ivy.features

import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.lifecycle.viewModelScope
import com.ivy.domain.features.FeatureGroup
import com.ivy.ui.ComposeViewModel
import com.ivy.ui.R
import com.ivy.domain.features.Features
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@Stable
@SuppressLint("StaticFieldLeak")
@HiltViewModel
class FeaturesViewModel @Inject constructor(
    private val features: Features,
    @ApplicationContext
    private val context: Context
) : ComposeViewModel<FeaturesUiState, FeaturesUiEvent>() {

    @Composable
    override fun uiState(): FeaturesUiState = FeaturesUiState(groups = getGroups())

    @SuppressLint("BuildListAdds")
    @Composable
    private fun getGroups(): ImmutableList<FeatureGroupViewState> = features.allFeatures
        .groupBy { it.group }
        .toSortedMap(compareBy { it?.name })
        .map { (group, items) ->
            FeatureGroupViewState(
                title = when (group) {
                    FeatureGroup.Account -> R.string.accounts
                    FeatureGroup.Category -> R.string.categories
                    else -> R.string.other
                },
                features = items.map {
                    FeatureViewState(
                        key = it.key,
                        text = featureTexts.getValue(it.key),
                        enabled = it.asEnabledState()
                    )
                }.toImmutableList()
            )
        }.toImmutableList()

    override fun onEvent(event: FeaturesUiEvent) {
        when (event) {
            is FeaturesUiEvent.ToggleFeature -> toggleFeature(event)
        }
    }

    private fun toggleFeature(event: FeaturesUiEvent.ToggleFeature) {
        viewModelScope.launch {
            val feature = features.allFeatures.find { feature -> feature.key == event.key }
            val enabled = feature?.enabledFlow(context)?.first() ?: false
            feature?.set(context, !enabled)
        }
    }
}
