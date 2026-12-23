package com.ivy.importdata.csvimport.flow.instructions

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.ivy.legacy.rootScreen
import com.ivy.ui.R

@Composable
fun MoneyManagerPraseSteps(
    onUploadClick: () -> Unit
) {
    val rootScreen = rootScreen()
    InstructionStep(
        number = 1,
        title = stringResource(R.string.export_excel_file)
    )

    InstructionStep(
        number = 2,
        title = stringResource(R.string.convert_xls_to_csv),
        description = stringResource(R.string.convert_xls_to_csv_description)
    ) {
        InstructionButton(
            icon = null,
            caption = stringResource(R.string.online_csv_converter_free),
            text = ZamzarXlsToCsvUrl
        ) {
            rootScreen.openUrlInBrowser(ZamzarXlsToCsvUrl)
        }
    }

    UploadFileStep(
        stepNumber = 3,
        onUploadClick = onUploadClick
    )
}

private const val ZamzarXlsToCsvUrl = "https://www.zamzar.com/converters/document/xls-to-csv/"
