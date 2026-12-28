package com.ivy.planned.list

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ivy.base.time.TimeProvider
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import javax.inject.Singleton

/** What Langganan shows, for as long as the app lives: also after a visit of one subscription. */
@Stable
@Singleton
class BillsMemory @Inject constructor(timeProvider: TimeProvider) {
    var month: YearMonth by mutableStateOf(YearMonth.from(timeProvider.localDateNow()))
    var day: LocalDate? by mutableStateOf(null)
    var isByAmount: Boolean by mutableStateOf(false)
    var isDoneOpen: Boolean by mutableStateOf(false)
    var goesToTop: Boolean by mutableStateOf(false)
    var asksNotification: Boolean by mutableStateOf(false)

    /** After Stop and Skip: the date may have lost its mark. */
    fun clearDay() {
        day = null
    }

    /** After a new subscription is saved: its month and date, the page at its top. */
    fun show(day: LocalDate, asksNotification: Boolean) {
        month = YearMonth.from(day)
        this.day = day
        isByAmount = false
        goesToTop = true
        this.asksNotification = asksNotification
    }
}
