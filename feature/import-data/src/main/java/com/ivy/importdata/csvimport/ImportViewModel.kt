package com.ivy.importdata.csvimport

import android.net.Uri
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ivy.data.backup.BackupDataUseCase
import com.ivy.data.backup.ImportResult
import com.ivy.data.file.FileSystem
import com.ivy.frp.test.TestIdlingResource
import com.ivy.legacy.domain.deprecated.logic.csv.CSVImporter
import com.ivy.legacy.domain.deprecated.logic.csv.model.ImportType
import com.ivy.legacy.utils.asLiveData
import com.ivy.navigation.ImportScreen
import com.ivy.navigation.Navigation
import com.ivy.onboarding.viewmodel.OnboardingViewModel
import com.ivy.wallet.domain.deprecated.logic.csv.CSVMapper
import com.ivy.wallet.domain.deprecated.logic.csv.CSVNormalizer
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.math.roundToInt
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import timber.log.Timber

@HiltViewModel
class ImportViewModel @Inject constructor(
    private val ivyContext: com.ivy.legacy.IvyWalletCtx,
    private val nav: Navigation,
    private val fileReader: FileSystem,
    private val csvNormalizer: CSVNormalizer,
    private val csvMapper: CSVMapper,
    private val csvImporter: CSVImporter,
    private val backupDataUseCase: BackupDataUseCase
) : ViewModel() {
    private val _importStep = MutableLiveData<ImportStep>()
    val importStep = _importStep.asLiveData()

    private val _importType = MutableLiveData<ImportType>()
    val importType = _importType.asLiveData()

    private val _importProgressPercent = MutableLiveData<Int>()
    val importProgressPercent = _importProgressPercent.asLiveData()

    private val _importResult = MutableLiveData<ImportResult>()
    val importResult = _importResult.asLiveData()

    private var finished = false

    /** Starts over after a finished import. Not at its end, or the leaving screen would change. */
    fun open() {
        if (finished) {
            finished = false
            _importStep.value = ImportStep.IMPORT_FROM
        }
    }

    fun start(screen: ImportScreen) {
        // Not when the screen is recreated while it restores or shows the result
        if (screen.restoreBackup && (importStep.value ?: ImportStep.IMPORT_FROM) == ImportStep.IMPORT_FROM) {
            setImportType(ImportType.IVY)
        }
        nav.onBackPressed[screen] = {
            when (importStep.value) {
                ImportStep.IMPORT_FROM -> false
                ImportStep.INSTRUCTIONS -> if (screen.restoreBackup) {
                    finished = true
                    false
                } else {
                    _importStep.value = ImportStep.IMPORT_FROM
                    true
                }

                ImportStep.LOADING -> {
                    // do nothing, disable back
                    true
                }

                ImportStep.RESULT -> {
                    _importStep.value = ImportStep.IMPORT_FROM
                    !screen.restoreBackup
                }

                null -> false
            }
        }
    }

    @ExperimentalStdlibApi
    fun uploadFile() {
        val importType = importType.value ?: return

        ivyContext.openFile { fileUri ->
            viewModelScope.launch {
                TestIdlingResource.increment()

                _importProgressPercent.value = 0
                _importStep.value = ImportStep.LOADING

                _importResult.value = if (isBackup(fileUri)) {
                    backupDataUseCase.importBackupFile(
                        backupFileUri = fileUri
                    ) { progressPercent ->
                        com.ivy.legacy.utils.uiThread {
                            _importProgressPercent.value =
                                (progressPercent * 100).roundToInt()
                        }
                    }
                } else {
                    restoreCSVFile(fileUri = fileUri, importType = importType)
                }

                _importStep.value = ImportStep.RESULT

                TestIdlingResource.decrement()
            }
        }
    }

    private suspend fun isBackup(fileUri: Uri): Boolean = com.ivy.legacy.utils.ioThread {
        fileReader.read(fileUri).getOrNull()?.let(::isWalletBackup) ?: false
    }

    @ExperimentalStdlibApi
    private suspend fun restoreCSVFile(fileUri: Uri, importType: ImportType): ImportResult {
        return com.ivy.legacy.utils.ioThread {
            val rawCSV = fileReader.read(
                uri = fileUri,
                charset = when (importType) {
                    ImportType.IVY -> Charsets.UTF_16
                    else -> Charsets.UTF_8
                }
            ).getOrNull()
            if (rawCSV.isNullOrBlank()) {
                return@ioThread ImportResult(
                    rowsFound = 0,
                    transactionsImported = 0,
                    accountsImported = 0,
                    categoriesImported = 0,
                    failedRows = persistentListOf()
                )
            }

            return@ioThread try {
                val normalizedCSV = csvNormalizer.normalize(
                    rawCSV = rawCSV,
                    importType = importType
                )

                val mapping = csvMapper.mapping(
                    type = importType,
                    headerRow = normalizedCSV.split("\n").getOrNull(0)
                )

                val result = csvImporter.import(
                    csv = normalizedCSV,
                    rowMapping = mapping,
                    onProgress = { progressPercent ->
                        com.ivy.legacy.utils.uiThread {
                            _importProgressPercent.value =
                                (progressPercent * 100).roundToInt()
                        }
                    }
                )

                if (result.failedRows.isNotEmpty()) {
                    Timber.e("Import failed rows: ${result.failedRows}")
                }

                result
            } catch (e: Exception) {
                e.printStackTrace()
                ImportResult(
                    rowsFound = 0,
                    transactionsImported = 0,
                    accountsImported = 0,
                    categoriesImported = 0,
                    failedRows = persistentListOf()
                )
            }
        }
    }

    fun setImportType(importType: ImportType) {
        _importType.value = importType
        _importStep.value = ImportStep.INSTRUCTIONS
    }

    fun skip(
        screen: ImportScreen,
        onboardingViewModel: OnboardingViewModel
    ) {
        if (screen.launchedFromOnboarding) {
            onboardingViewModel.importSkip()
        }

        nav.back()
        finished = true
    }

    fun finish(
        screen: ImportScreen,
        onboardingViewModel: OnboardingViewModel
    ) {
        if (screen.launchedFromOnboarding) {
            val importSuccess = importResult.value?.transactionsImported?.let { it > 0 } ?: false
            onboardingViewModel.importFinished(
                success = importSuccess
            )
        }

        nav.back()
        finished = true
    }
}

/** A backup is a ZIP or a JSON object, whatever the file is named. Anything else is read as CSV. */
internal fun isWalletBackup(content: String): Boolean =
    content.startsWith("PK\u0003\u0004") ||
        content.trimStart { it.isWhitespace() || it == '\u0000' || it == '\uFFFD' }.startsWith("{")
