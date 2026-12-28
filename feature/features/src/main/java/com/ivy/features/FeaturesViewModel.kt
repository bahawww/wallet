package com.ivy.features

import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.ivy.base.legacy.SharedPrefs
import com.ivy.domain.features.Features
import com.ivy.ui.ComposeViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@Stable
@SuppressLint("StaticFieldLeak")
@HiltViewModel
class FeaturesViewModel @Inject constructor(
    private val features: Features,
    private val sharedPrefs: SharedPrefs,
    @ApplicationContext
    private val context: Context
) : ComposeViewModel<FeaturesUiState, FeaturesUiEvent>() {

    private var countsTransfers by mutableStateOf(readCountsTransfers())

    @Composable
    override fun uiState(): FeaturesUiState = FeaturesUiState(
        checked = FeatureSwitch.entries.associateWith { switch ->
            switch.feature?.invoke(features)?.asEnabledState() ?: countsTransfers
        }.toImmutableMap()
    )

    override fun onEvent(event: FeaturesUiEvent) {
        when (event) {
            is FeaturesUiEvent.Toggle -> toggle(event.switch)
        }
    }

    private fun toggle(switch: FeatureSwitch) {
        val feature = switch.feature?.invoke(features)
        if (feature == null) {
            countsTransfers = !countsTransfers
            sharedPrefs.putBoolean(SharedPrefs.TRANSFERS_AS_INCOME_EXPENSE, countsTransfers)
        } else {
            viewModelScope.launch {
                feature.set(context, !(feature.enabledFlow(context).first() ?: false))
            }
        }
    }

    private fun readCountsTransfers(): Boolean = sharedPrefs.getBoolean(
        SharedPrefs.TRANSFERS_AS_INCOME_EXPENSE,
        SharedPrefs.TRANSFERS_AS_INCOME_EXPENSE_DEFAULT
    )
}
