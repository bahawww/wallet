package com.ivy.importdata.csv

import android.net.Uri
import com.ivy.base.model.TransactionType
import com.ivy.legacy.domain.deprecated.logic.csv.model.ImportType
import java.util.UUID

sealed interface ImportEvent {
    data class PickApp(val app: ImportType) : ImportEvent
    data object PickBackupSource : ImportEvent
    data class FilePicked(val uri: Uri) : ImportEvent
    data class OpenField(val field: ImportField) : ImportEvent
    data class OpenList(val kind: DetailKind) : ImportEvent
    data object CloseSheet : ImportEvent

    /** [column] null = "Nggak ada". */
    data class PickColumn(val column: Int?) : ImportEvent
    data object PickMinus : ImportEvent

    @Suppress("DataClassTypedIDs") // the ids that the rows of the kit have
    data class PickAccount(val id: UUID) : ImportEvent
    data class Multiplier(val value: Int) : ImportEvent
    data class DateOrder(val value: DateMetadata) : ImportEvent
    data class Word(val type: TransactionType, val value: String) : ImportEvent
    data object Import : ImportEvent
    data object AskUndo : ImportEvent
    data object ConfirmPopup : ImportEvent
    data object DismissPopup : ImportEvent
    data object AdjustColumns : ImportEvent
    data object MessageShown : ImportEvent
}
