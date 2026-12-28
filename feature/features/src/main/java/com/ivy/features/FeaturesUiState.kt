package com.ivy.features

import kotlinx.collections.immutable.ImmutableMap

data class FeaturesUiState(
    val checked: ImmutableMap<FeatureSwitch, Boolean>,
)
