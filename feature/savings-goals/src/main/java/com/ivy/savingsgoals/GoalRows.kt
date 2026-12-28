package com.ivy.savingsgoals

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.ivy.ui.R
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.LocalKitOverlay
import com.ivy.ui.kit.frame.kitLocale
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/** "Agu 2027" */
@Composable
internal fun monthName(month: YearMonth): String =
    DateTimeFormatter.ofPattern("MMM yyyy", kitLocale()).format(month)

/** "Agustus 2027", as TalkBack reads it. */
@Composable
internal fun fullMonthName(month: YearMonth): String =
    DateTimeFormatter.ofPattern("MMMM yyyy", kitLocale()).format(month)

/** "Belum kesimpan" with "Coba lagi". */
@Composable
internal fun failedToast(): OnGoalFailed {
    val overlay = LocalKitOverlay.current
    val text = stringResource(R.string.k3_common_not_saved)
    val retryLabel = stringResource(R.string.k3_common_retry)
    return { retry ->
        overlay.show(KitToast(text, retryLabel, isError = true) { retry() })
    }
}
