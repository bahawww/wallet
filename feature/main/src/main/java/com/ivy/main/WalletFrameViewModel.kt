package com.ivy.main

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ivy.base.legacy.SharedPrefs
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.db.dao.read.TransactionTemplateDao
import com.ivy.data.repository.CurrencyRepository
import com.ivy.domain.features.Features
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What the window of the app knows without a screen. */
@HiltViewModel
class WalletFrameViewModel @Inject constructor(
    private val sharedPrefs: SharedPrefs,
    private val currencyRepository: CurrencyRepository,
    private val templateDao: TransactionTemplateDao,
    dataObserver: DataObserver,
    features: Features,
    @ApplicationContext context: Context,
) : ViewModel() {

    val hidesAmounts: StateFlow<Boolean> = setting(SharedPrefs.HIDE_CURRENT_BALANCE)
    val hidesIncome: StateFlow<Boolean> = setting(SharedPrefs.HIDE_INCOME)

    /** 7 8 9 above on the keypads. */
    val isCalculatorOrder: StateFlow<Boolean> = features.standardKeypadLayout.enabledFlow(context)
        .map { it == false }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    var baseCurrency by mutableStateOf("IDR")
        private set

    var hasTemplates by mutableStateOf(false)
        private set

    init {
        viewModelScope.launch {
            // A restored backup can have another main currency
            dataObserver.writeEvents.collect { if (it == DataWriteEvent.AllDataChange) read() }
        }
    }

    /** Reads again what another page can have changed. */
    fun read() {
        viewModelScope.launch {
            baseCurrency = currencyRepository.getBaseCurrency().code
            hasTemplates = templateDao.findAll().isNotEmpty()
        }
    }

    private fun setting(key: String): StateFlow<Boolean> = sharedPrefs.flow(key, false)
        .stateIn(viewModelScope, SharingStarted.Eagerly, sharedPrefs.getBoolean(key, false))
}
