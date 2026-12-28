package com.ivy.importdata.csv

import androidx.compose.runtime.Immutable
import com.ivy.base.model.TransactionType
import com.ivy.legacy.domain.deprecated.logic.csv.model.ImportType
import com.ivy.ui.kit.model.TileUi
import com.ivy.ui.kit.model.TxUi
import kotlinx.collections.immutable.ImmutableList
import java.util.UUID

/** One page with steps: they go forward to the right. */
enum class ImportStep { Source, How, Check, Running, Result }

@Immutable
data class ImportState(
    val step: ImportStep,
    /** "Balikin backup": the same steps for a ZIP or JSON file. */
    val isBackup: Boolean,
    val app: ImportType?,
    val undo: UndoUi?,
    val fileName: String,
    /** Null while the file is read. */
    val check: CheckUi?,
    val progress: Float,
    val sheet: ImportSheet?,
    val result: ResultUi?,
    val lists: ListsUi,
    val popup: ImportPopup?,
    /** The required row to scroll to. */
    val missing: ImportField?,
    /** The column of the paper to mark and to scroll to. */
    val markedColumn: Int?,
    val message: ImportMessage?,
)

@Immutable
data class UndoUi(val isBackup: Boolean, val count: Int)

/** The paper and the rows below it. [header] is empty for a backup, whose columns the screen names. */
@Immutable
data class CheckUi(
    val count: Int,
    val header: ImmutableList<String>,
    val rows: ImmutableList<ImmutableList<String>>,
    val rightAligned: ImmutableList<Boolean>,
    val fields: ImmutableList<FieldUi>,
    val details: ImmutableList<DetailUi>,
)

/** [value] = the column of the file or the one account. */
@Immutable
data class FieldUi(
    val field: ImportField,
    val value: String?,
    val isMinus: Boolean,
    val isMatched: Boolean,
)

enum class DetailKind { Accounts, Categories, Bills, Skipped, Unread, Columns }

/** [count] null = "Atur sendiri". */
@Immutable
data class DetailUi(val kind: DetailKind, val count: Int?)

@Immutable
data class ColumnOptionUi(val name: String, val sample: String)

@Immutable
data class WordUi(val type: TransactionType, val word: String, val count: Int)

@Suppress("DataClassTypedIDs") // the ids that the rows of the kit have
@Immutable
data class AccountOptionUi(val id: UUID, val name: String, val tile: TileUi)

/** The sheet of one row. A null setting is one which this row does not have. */
@Suppress("DataClassTypedIDs") // the ids that the rows of the kit have
@Immutable
data class FieldSheetUi(
    val field: ImportField,
    val options: ImmutableList<ColumnOptionUi>,
    val selected: Int?,
    val isMinus: Boolean,
    val multiplier: Int?,
    val dateOrder: DateMetadata?,
    val words: ImmutableList<WordUi>,
    val accounts: ImmutableList<AccountOptionUi>,
    val accountId: UUID?,
)

@Immutable
sealed interface ImportSheet {
    data class Field(val value: FieldSheetUi) : ImportSheet
    data class Names(val kind: DetailKind) : ImportSheet
}

@Immutable
sealed interface ImportPopup {
    data object Restore : ImportPopup
    data class Undo(val isBackup: Boolean, val count: Int) : ImportPopup
}

enum class ImportError { NotCsv, Photo, Empty, NotBackup, Failed }

@Immutable
data class ResultUi(
    /** Set = the file gave nothing and only this is shown. */
    val error: ImportError?,
    /** Less than half of the rows could be read, so nothing was written. */
    val isRejected: Boolean,
    val number: Int,
    /** The rows of a rejected file, and their one reason if they share it. */
    val total: Int,
    val reason: String?,
    val details: ImmutableList<DetailUi>,
    val canUndo: Boolean,
)

@Immutable
data class NamedUi(val tile: TileUi, val name: String, val amount: Double?, val currency: String)

/** [date] is the text of the file, only for a row whose date cannot be read. */
@Immutable
data class UnreadUi(val line: Int, val name: String, val reason: String, val date: String)

@Immutable
data class ListsUi(
    val accounts: ImmutableList<NamedUi>,
    val categories: ImmutableList<NamedUi>,
    val bills: ImmutableList<NamedUi>,
    val skipped: ImmutableList<TxUi>,
    val unread: ImmutableList<UnreadUi>,
)

enum class ImportMessage { Photo, Undone, UndoFailed }
