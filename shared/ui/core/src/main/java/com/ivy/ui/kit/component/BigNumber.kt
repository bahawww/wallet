package com.ivy.ui.kit.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitSign
import com.ivy.ui.kit.frame.LocalBaseCurrency
import com.ivy.ui.kit.frame.heroEdge

/** Padding above and below the number, the table of 03. [Form] = below the Segmented of a form, [FormTop] = a form without one. */
enum class BigPlace { Page, UnderSegment, Form, FormTop, Sheet }

/** Code = "Rp" or "USD". Symbol = "$" where there is one: forms, sheets, one transaction, Kurs. None = a count, "352 baris". */
enum class BigUnit { Code, Symbol, None }

/** What a tap opens: the arrow beside a label or at the end of a row. */
enum class KitOpens { Nothing, Page, Sheet }

/**
 * [value] null = still loading: the block of "Skeleton" in 02, as wide as [loadingText] ("12.450.000"); [isLabelLoading] = also a block in the place of the label. [isFailed] = a short line in the place of the number. [typed] = `entry.text`, takes the place of the value, with a cursor while
 * [hasCursor] (never drawn in a snapshot). [isStrong] = label in on w600: MissingField, "Sisa GoPay". [flyKey] = `hd-...`.
 * [end] stands at the right edge in the middle of the number: the pencil of one transaction.
 * The number carries [heroEdge], except in a sheet: KitBar(mini) waits for it.
 * Under Hide saldo the number is dots; a typed one is not.
 */
@Composable
fun BigNumber(
    value: Double?,
    label: String,
    modifier: Modifier = Modifier,
    currency: String = LocalBaseCurrency.current,
    unit: BigUnit = BigUnit.Code,
    sign: KitSign = KitSign.Minus,
    isIncome: Boolean = false,
    onClick: (() -> Unit)? = null,
    opens: KitOpens = KitOpens.Nothing,
    place: BigPlace = BigPlace.Page,
    top: Dp = place.top(),
    bottom: Dp = place.bottom(),
    typed: String? = null,
    hasCursor: Boolean = typed != null,
    isStrong: Boolean = false,
    isFailed: Boolean = false,
    loadingText: String? = null,
    isLabelLoading: Boolean = false,
    flyKey: String? = null,
    end: (@Composable () -> Unit)? = null,
) {
    TODO("03 BigNumber")
}

@Composable
fun BigPlace.top(): Dp = when (this) {
    BigPlace.Page, BigPlace.FormTop -> 14.dp
    BigPlace.UnderSegment -> 26.dp
    BigPlace.Form -> if (Kit.window.pendek) 14.dp else 26.dp
    BigPlace.Sheet -> 6.dp
}

@Composable
fun BigPlace.bottom(): Dp = when (this) {
    BigPlace.Page, BigPlace.UnderSegment -> 28.dp
    BigPlace.FormTop -> 26.dp
    BigPlace.Form -> if (Kit.window.pendek) 12.dp else 26.dp
    BigPlace.Sheet -> 18.dp
}
