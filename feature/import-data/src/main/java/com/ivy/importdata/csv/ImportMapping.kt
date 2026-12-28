package com.ivy.importdata.csv

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableMap
import java.util.UUID

/** What a column of a file can stand for. The first four are required. */
enum class ImportField {
    Amount, Type, Date, Account, ToAccount, Received, ToCurrency, Title, Category, Note, Currency;

    val isRequired: Boolean get() = ordinal <= Account.ordinal
    val isTransfer: Boolean get() = this == ToAccount || this == Received || this == ToCurrency
}

data class TrnTypeMetadata(
    val income: String,
    val expense: String,
    val transfer: String?,
)

enum class DateMetadata {
    MonthFirst, DateFirst
}

/** The column of each field, and how it is read. */
@Suppress("DataClassTypedIDs") // the id of the account row
@Immutable
data class ImportMapping(
    val columns: ImmutableMap<ImportField, Int>,
    /** 1, 10 or 100 times; -10 and -100 divide. */
    val multiplier: Int,
    val receivedMultiplier: Int,
    val date: DateMetadata,
    /** The type of a row is the sign of its amount. */
    val isMinusType: Boolean,
    val words: TrnTypeMetadata,
    /** The one account of the whole file, instead of a column. */
    val accountId: UUID?,
)
