package com.ivy.data.backup

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.legacy.Theme
import com.ivy.base.legacy.unzip
import com.ivy.base.legacy.zip
import com.ivy.base.threading.DispatchersProvider
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.db.DatabaseTransaction
import com.ivy.data.db.dao.read.AccountDao
import com.ivy.data.db.dao.read.BudgetDao
import com.ivy.data.db.dao.read.CategoryDao
import com.ivy.data.db.dao.read.LoanDao
import com.ivy.data.db.dao.read.LoanRecordDao
import com.ivy.data.db.dao.read.PlannedPaymentRuleDao
import com.ivy.data.db.dao.read.SavingsGoalDao
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.db.dao.read.TagAssociationDao
import com.ivy.data.db.dao.read.TagDao
import com.ivy.data.db.dao.read.TransactionDao
import com.ivy.data.db.dao.read.TransactionTemplateDao
import com.ivy.data.db.dao.write.WriteAccountDao
import com.ivy.data.db.dao.write.WriteBudgetDao
import com.ivy.data.db.dao.write.WriteCategoryDao
import com.ivy.data.db.dao.write.WriteLoanDao
import com.ivy.data.db.dao.write.WriteLoanRecordDao
import com.ivy.data.db.dao.write.WritePlannedPaymentRuleDao
import com.ivy.data.db.dao.write.WriteSavingsGoalDao
import com.ivy.data.db.dao.write.WriteSettingsDao
import com.ivy.data.db.dao.write.WriteTagAssociationDao
import com.ivy.data.db.dao.write.WriteTagDao
import com.ivy.data.db.dao.write.WriteTransactionDao
import com.ivy.data.db.dao.write.WriteTransactionTemplateDao
import com.ivy.data.file.FileSystem
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.TagRepository
import com.ivy.data.repository.mapper.AccountMapper
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import javax.inject.Inject

// TODO: Legacy code, needs improvements
class BackupDataUseCase @Inject constructor(
    private val accountDao: AccountDao,
    private val budgetDao: BudgetDao,
    private val categoryDao: CategoryDao,
    private val loanRecordDao: LoanRecordDao,
    private val loanDao: LoanDao,
    private val plannedPaymentRuleDao: PlannedPaymentRuleDao,
    private val settingsDao: SettingsDao,
    private val transactionDao: TransactionDao,
    private val transactionWriter: WriteTransactionDao,
    private val sharedPrefs: SharedPrefs,
    private val accountRepository: AccountRepository,
    private val accountMapper: AccountMapper,
    private val categoryRepository: CategoryRepository,
    private val tagRepository: TagRepository,
    private val accountWriter: WriteAccountDao,
    private val categoryWriter: WriteCategoryDao,
    private val settingsWriter: WriteSettingsDao,
    private val budgetWriter: WriteBudgetDao,
    private val loanWriter: WriteLoanDao,
    private val loanRecordWriter: WriteLoanRecordDao,
    private val plannedPaymentRuleWriter: WritePlannedPaymentRuleDao,
    @ApplicationContext
    private val context: Context,
    private val json: Json,
    private val dispatchersProvider: DispatchersProvider,
    private val fileSystem: FileSystem,
    private val dataObserver: DataObserver,
    private val tagsReader: TagDao,
    private val tagAssociationReader: TagAssociationDao,
    private val tagsWriter: WriteTagDao,
    private val tagAssociationWriter: WriteTagAssociationDao,
    private val savingsGoalDao: SavingsGoalDao,
    private val savingsGoalWriter: WriteSavingsGoalDao,
    private val transactionTemplateDao: TransactionTemplateDao,
    private val transactionTemplateWriter: WriteTransactionTemplateDao,
    private val databaseTransaction: DatabaseTransaction,
) {
    /** Returns the size of the JSON in the ZIP file. */
    suspend fun exportToFile(
        zipFileUri: Uri
    ): Long {
        val jsonString = generateJsonBackup()
        val file = createJsonDataFile(jsonString)
        return try {
            zip(context = context, zipFileUri, listOf(file))
            file.length()
        } finally {
            file.delete()
        }
    }

    private fun createJsonDataFile(jsonString: String): File {
        val fileNamePrefix = "data"
        val fileNameSuffix = ".json"
        val outputDir = context.cacheDir

        val file = File.createTempFile(fileNamePrefix, fileNameSuffix, outputDir)
        FileOutputStream(file).use { it.write(jsonString.toByteArray(Charsets.UTF_16)) }

        return file
    }

    suspend fun generateJsonBackup(): String {
        return withContext(dispatchersProvider.io) {
            val accounts = async { accountDao.findAll() }
            val budgets = async { budgetDao.findAll() }
            val categories = async { categoryDao.findAll() }
            val loanRecords = async { loanRecordDao.findAll() }
            val loans = async { loanDao.findAll() }
            val plannedPaymentRules =
                async { plannedPaymentRuleDao.findAll() }
            val settings = async { settingsDao.findAll() }
            val transactions = async {
                // Without the skipped planned payments a restore would generate them again
                transactionDao.findAll() +
                    transactionDao.findByIsSyncedAndIsDeleted(synced = false, deleted = true)
            }
            val sharedPrefs = async { getSharedPrefsData() }
            val tags = async { tagsReader.findAll() }
            val tagAssociations = async { tagAssociationReader.findAll() }
            val savingsGoals = async { savingsGoalDao.findAll() }
            val transactionTemplates = async { transactionTemplateDao.findAll() }

            val completeData = IvyWalletCompleteData(
                accounts = accounts.await(),
                budgets = budgets.await(),
                categories = categories.await(),
                loanRecords = loanRecords.await(),
                loans = loans.await(),
                plannedPaymentRules = plannedPaymentRules.await(),
                settings = settings.await(),
                transactions = transactions.await(),
                sharedPrefs = sharedPrefs.await(),
                tags = tags.await(),
                tagAssociations = tagAssociations.await(),
                savingsGoals = savingsGoals.await(),
                transactionTemplates = transactionTemplates.await()
            )

            json.encodeToString(completeData)
        }
    }

    private fun getSharedPrefsData(): HashMap<String, String> {
        val hashmap = HashMap<String, String>()
        hashmap[SharedPrefs.SHOW_NOTIFICATIONS] =
            sharedPrefs.getBoolean(SharedPrefs.SHOW_NOTIFICATIONS, true).toString()

        hashmap[SharedPrefs.APP_LOCK_ENABLED] =
            sharedPrefs.getBoolean(SharedPrefs.APP_LOCK_ENABLED, false).toString()

        hashmap[SharedPrefs.HIDE_CURRENT_BALANCE] =
            sharedPrefs.getBoolean(SharedPrefs.HIDE_CURRENT_BALANCE, false).toString()

        hashmap[SharedPrefs.TRANSFERS_AS_INCOME_EXPENSE] =
            sharedPrefs.getBoolean(
                SharedPrefs.TRANSFERS_AS_INCOME_EXPENSE,
                SharedPrefs.TRANSFERS_AS_INCOME_EXPENSE_DEFAULT
            ).toString()

        hashmap[SharedPrefs.AMOLED_DARK_MODE] =
            sharedPrefs.getBoolean(SharedPrefs.AMOLED_DARK_MODE, false).toString()

        return hashmap
    }

    suspend fun importBackupFile(
        backupFileUri: Uri,
        onProgress: suspend (progressPercent: Double) -> Unit
    ): ImportResult = withContext(dispatchersProvider.io) {
        return@withContext try {
            val jsonString = try {
                extractAndReadBackupZip(backupFileUri, onProgress)
            } catch (e: Exception) {
                fileSystem.read(backupFileUri, Charsets.UTF_16).getOrNull()
            } ?: ""

            importJson(jsonString, onProgress)
        } catch (e: Exception) {
            Timber.e("Import error: $e")
            ImportResult(
                rowsFound = 0,
                transactionsImported = 0,
                accountsImported = 0,
                categoriesImported = 0,
                failedRows = persistentListOf()
            )
        } finally {
            withContext(NonCancellable) { dataObserver.post(DataWriteEvent.AllDataChange) }
        }
    }

    private suspend fun extractAndReadBackupZip(
        backupFileUri: Uri,
        onProgress: suspend (progressPercent: Double) -> Unit
    ): String? {
        val folderName = "backup" + System.currentTimeMillis()
        val cacheFolderPath = File(context.cacheDir, folderName)

        try {
            unzip(context, backupFileUri, cacheFolderPath)

            val filesArray = cacheFolderPath.listFiles()

            onProgress(0.05)

            if (filesArray == null || filesArray.isEmpty()) {
                error("Couldn't unzip")
            }

            val filesList = filesArray.toList().filter {
                hasJsonExtension(it)
            }

            onProgress(0.1)

            if (filesList.size != 1) {
                error("Didn't unzip exactly one file.")
            }

            return fileSystem.read(filesList[0].toUri(), Charsets.UTF_16).getOrNull()
        } finally {
            cacheFolderPath.deleteRecursively()
        }
    }

    suspend fun importJson(
        jsonString: String,
        onProgress: suspend (Double) -> Unit = {},
    ): ImportResult {
        val modifiedJsonString = accommodateExistingAccountsAndCategories(jsonString)
        val ivyWalletCompleteData = modifiedJsonString?.let {
            json.decodeFromString<IvyWalletCompleteData>(it)
        } ?: error("Failed to parse backup JSON.")

        onProgress(0.4)
        insertDataToDb(completeData = ivyWalletCompleteData, onProgress = onProgress)
        onProgress(1.0)

        val transactionsCount = ivyWalletCompleteData.transactions.count { !it.isDeleted }
        return ImportResult(
            rowsFound = transactionsCount,
            transactionsImported = transactionsCount,
            accountsImported = ivyWalletCompleteData.accounts.size,
            categoriesImported = ivyWalletCompleteData.categories.size,
            failedRows = persistentListOf()
        )
    }

    private suspend fun accommodateExistingAccountsAndCategories(jsonString: String?): String? {
        if (jsonString == null) return null

        val ivyWalletCompleteData = json.decodeFromString<IvyWalletCompleteData>(jsonString)
        val replacementPairs = getReplacementPairs(ivyWalletCompleteData)

        var modifiedString = jsonString
        replacementPairs.forEach {
            modifiedString = modifiedString!!.replace(it.first.toString(), it.second.toString())
        }

        return modifiedString
    }

    private suspend fun insertDataToDb(
        completeData: IvyWalletCompleteData,
        onProgress: suspend (progressPercent: Double) -> Unit = {}
    ) {
        // Leaving the screen must not separate a saved database from its memos and preferences
        withContext(dispatchersProvider.io + NonCancellable) {
            databaseTransaction.run { saveToDb(completeData, onProgress) }

            accountRepository.invalidateMemo()
            categoryRepository.invalidateMemo()
            tagRepository.invalidateMemo()

            listOf(
                SharedPrefs.SHOW_NOTIFICATIONS,
                SharedPrefs.APP_LOCK_ENABLED,
                SharedPrefs.HIDE_CURRENT_BALANCE,
                SharedPrefs.TRANSFERS_AS_INCOME_EXPENSE,
                SharedPrefs.AMOLED_DARK_MODE,
            ).forEach { key ->
                completeData.sharedPrefs[key]?.let { sharedPrefs.putBoolean(key, it.toBoolean()) }
            }
            // An older backup has AMOLED as a theme, which saveToDb stores as dark
            if (completeData.settings.any { it.theme == Theme.AMOLED_DARK }) {
                sharedPrefs.putBoolean(SharedPrefs.AMOLED_DARK_MODE, true)
            }
            // The budgets that came with the backup are recorded by the next check, not announced
            sharedPrefs.remove(SharedPrefs.BUDGET_ALERTS_SEEN)

            onProgress(0.9)
        }
    }

    /**
     * Writes with the DAOs only: a repository would memoize and announce rows that can still be
     * rolled back, and waiting for its lock inside the transaction can deadlock.
     */
    private suspend fun saveToDb(
        completeData: IvyWalletCompleteData,
        onProgress: suspend (progressPercent: Double) -> Unit
    ) {
        // An account without a currency takes the base currency, which must be the restored one
        if (completeData.settings.isNotEmpty()) {
            settingsWriter.deleteAll()
            settingsWriter.saveMany(
                completeData.settings.map {
                    if (it.theme == Theme.AMOLED_DARK) it.copy(theme = Theme.DARK) else it
                }
            )
        }

        transactionWriter.saveMany(completeData.transactions)
        onProgress(0.6)

        val accounts = with(accountMapper) {
            completeData.accounts.mapNotNull { entity ->
                entity.toDomain().getOrNull()?.toEntity()
            }
        }
        accountWriter.saveMany(accounts)
        // A goal without its account has no balance and no currency
        val accountIds = accountDao.findAll().map { it.id }.toSet()
        savingsGoalWriter.saveMany(completeData.savingsGoals.filter { it.accountId in accountIds })
        // And a template would record an entry on an account that does not exist
        transactionTemplateWriter.saveMany(
            completeData.transactionTemplates.filter {
                it.accountId in accountIds && (it.toAccountId == null || it.toAccountId in accountIds)
            }
        )
        budgetWriter.saveMany(completeData.budgets)
        categoryWriter.saveMany(completeData.categories)
        onProgress(0.7)

        loanWriter.saveMany(completeData.loans)
        loanRecordWriter.saveMany(completeData.loanRecords)
        onProgress(0.8)

        tagsWriter.save(completeData.tags)
        tagAssociationWriter.save(completeData.tagAssociations)
        plannedPaymentRuleWriter.saveMany(completeData.plannedPaymentRules)
    }

    /** This is used to replace account & category Ids in backup data with existing Ids
     *  This removes the problem of duplicate Accounts & Categories
     *
     *  returns a Pair<A,B> of IDs where A is the UUID that needs to be replaced with B
     */
    private suspend fun getReplacementPairs(
        completeData: IvyWalletCompleteData
    ): List<Pair<UUID, UUID>> {
        return withContext(dispatchersProvider.io) {
            val existingAccountsList = accountDao.findAll()
            val existingCategoryList = categoryDao.findAll()

            val accountsReplace = replacementsByName(
                existing = existingAccountsList.map { it.name to it.id },
                backup = completeData.accounts.map { it.name to it.id }
            )
            val categoriesReplace = replacementsByName(
                existing = existingCategoryList.map { it.name to it.id },
                backup = completeData.categories.map { it.name to it.id }
            )

            accountsReplace + categoriesReplace
        }
    }

    /**
     * Matches a backup item to an existing one only when the name is unique on both sides
     * and neither id is already known to the other side.
     */
    private fun replacementsByName(
        existing: List<Pair<String, UUID>>,
        backup: List<Pair<String, UUID>>
    ): List<Pair<UUID, UUID>> {
        val existingIds = existing.map { it.second }.toSet()
        val backupIds = backup.map { it.second }.toSet()
        val existingByName = existing.groupBy({ it.first }, { it.second })

        return backup.groupBy({ it.first }, { it.second }).mapNotNull { (name, ids) ->
            val backupId = ids.singleOrNull() ?: return@mapNotNull null
            val existingId = existingByName[name]?.singleOrNull() ?: return@mapNotNull null
            (backupId to existingId).takeIf {
                backupId !in existingIds && existingId !in backupIds
            }
        }
    }

    private fun hasJsonExtension(file: File): Boolean {
        val name = file.name
        val lastIndexOf = name.lastIndexOf(".")
        if (lastIndexOf == -1) {
            return false
        }

        return (name.substring(lastIndexOf).equals(".json", true))
    }
}
