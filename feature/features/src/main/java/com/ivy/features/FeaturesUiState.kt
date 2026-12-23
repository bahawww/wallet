package com.ivy.features

import androidx.annotation.StringRes
import kotlinx.collections.immutable.ImmutableList

data class FeaturesUiState(
    val groups: ImmutableList<FeatureGroupViewState>,
)

data class FeatureGroupViewState(
    @StringRes val title: Int,
    val features: ImmutableList<FeatureViewState>,
)

data class FeatureViewState(
    val key: String,
    val text: FeatureText,
    val enabled: Boolean,
)
