package com.ivy.ui.kit.filter

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable

/** Everything is text already, Hide saldo does not cover it. [filter] = the chips, "Makan, BCA", "" = none. [end] = the rows of ReceiptTotals, the last one is the big one. */
@Immutable
class PdfReport(
    val period: String,
    val filter: String,
    val amount: String,
    val label: String,
    val rows: List<PdfRow>,
    val end: List<Pair<String, String>>,
)

/** [day] = "24 Des", the page writes it only where the day begins. [note] = note and tags. [baseAmount] = below an amount in another currency. */
@Immutable
class PdfRow(
    val day: String,
    val name: String,
    val note: String?,
    val category: String,
    val account: String,
    val amount: String,
    val baseAmount: String? = null,
)

/** On IO. Throws what the phone throws. */
@Suppress("UnusedParameter")
fun writePdf(context: Context, report: PdfReport, uri: Uri): Unit = TODO("filter-export 3.")
