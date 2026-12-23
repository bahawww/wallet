package com.ivy.importdata.csvimport.flow.instructions

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.ivy.ui.R

@Composable
fun IvyWalletSteps(
    onUploadClick: () -> Unit
) {
    InstructionStep(
        number = 1,
        title = stringResource(R.string.export_data),
        description = stringResource(R.string.ivy_export_backup_hint)
    )

    UploadFileStep(
        stepNumber = 2,
        text = stringResource(R.string.upload_ivy_backup_title),
        btnTitle = stringResource(R.string.upload_ivy_backup_button),
        onUploadClick = onUploadClick
    )
}
