package com.ivy.features

sealed interface FeaturesUiEvent {
    data class Toggle(val switch: FeatureSwitch) : FeaturesUiEvent
}
