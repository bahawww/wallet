package com.ivy.data.backup

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.legacy.Theme
import com.ivy.base.legacy.unzip
import com.ivy.base.legacy.zip
import com.ivy.base.model.TransactionType
import com.ivy.base.threading.DispatchersProvider
import com.ivy.base.time.TimeProvider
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
import com.ivy.data.db.entity.TagAssociationEntity
import com.ivy.data.db.entity.TransactionEntity
import com.ivy.data.file.FileSystem
import com.ivy.data.model.AccountId
import com.ivy.data.model.TransactionId
import com.ivy.data.model.isOpening
import com.ivy.data.model.openingId
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.TagRepository
import com.ivy.data.repository.mapper.AccountMapper
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber

// TODO: Legacy code, needs improvements
@Suppress("LongParameterList")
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
    private val timeProvider: TimeProvider,
) {
    /**
     * Returns the size of the JSON in the ZIP file. A caller which still has to check the file
     * passes [markDone] = false and calls [markBackedUp] itself.
     */
    suspend fun exportToFile(
        zipFileUri: Uri,
        markDone: Boolean = true,
    ): Long {
        val jsonString = generateJsonBackup()
        val file = createJsonDataFile(jsonString)
        return try {
            zip(context = context, zipFileUri, listOf(file))
            if (markDone) markBackedUp()
            file.length()
        } finally {
            file.delete()
        }
    }

    fun markBackedUp() {
        sharedPrefs.putLong(SharedPrefs.LAST_BACKUP_AT, timeProvider.utcNow().toEpochMilli())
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
        return withContext(dispatchersProvider.io) { json.encodeToString(backupData()) }
    }

    private suspend fun backupData(): IvyWalletCompleteData {
        return withContext(dispatchersProvider.io) {
            val accounts = async { accountDao.findAll() }
            val budgets = async { budgetDao.findAll() }
            val categories = async { categoryDao.findAll() }
            val loanRecords = async { loanRecordDao.findAll() }
            val loans = async { loanDao.findAll() }
            val plannedPaymentRules = async {
                plannedPaymentRuleDao.findAll() + plannedPaymentRuleDao.findStopped()
            }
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

            IvyWalletCompleteData(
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

        hashmap[SharedPrefs.HIDE_TOTAL_BALANCE] =
            sharedPrefs.getBoolean(SharedPrefs.HIDE_TOTAL_BALANCE, false).toString()

        hashmap[SharedPrefs.HIDE_ACCOUNT_BALANCES] =
            sharedPrefs.getBoolean(SharedPrefs.HIDE_ACCOUNT_BALANCES, false).toString()

        hashmap[SharedPrefs.TRANSFERS_AS_INCOME_EXPENSE] =
            sharedPrefs.getBoolean(
                SharedPrefs.TRANSFERS_AS_INCOME_EXPENSE,
                SharedPrefs.TRANSFERS_AS_INCOME_EXPENSE_DEFAULT
            ).toString()

        hashmap[SharedPrefs.AMOLED_DARK_MODE] =
            sharedPrefs.getBoolean(SharedPrefs.AMOLED_DARK_MODE, false).toString()

        hashmap[SharedPrefs.START_DATE_OF_MONTH] =
            sharedPrefs.getInt(SharedPrefs.START_DATE_OF_MONTH, 1).toString()

        hashmap[SharedPrefs.ACCOUNTS_OWN_ORDER] =
            sharedPrefs.getBoolean(SharedPrefs.ACCOUNTS_OWN_ORDER, false).toString()

        // Missing until the upgrade to 3.0 ran, and then show_notifications stands for all of them
        NotificationKeys.filter(sharedPrefs::has).forEach {
            hashmap[it] = sharedPrefs.getBoolean(it, false).toString()
        }

        hashmap[SharedPrefs.NOTIF_DAILY_MINUTE] = sharedPrefs.getInt(
            SharedPrefs.NOTIF_DAILY_MINUTE,
            SharedPrefs.NOTIF_DAILY_MINUTE_DEFAULT
        ).toString()

        hashmap[SharedPrefs.RATES_LIST] = sharedPrefs.getString(SharedPrefs.RATES_LIST, "").orEmpty()

        return hashmap
    }

    /** Writes nothing. Null when the file is not a backup of this app, so it never shows as an empty one. */
    @Suppress("TooGenericExceptionCaught")
    suspend fun readBackup(uri: Uri): IvyWalletCompleteData? = withContext(dispatchersProvider.io) {
        try {
            json.decodeFromString<IvyWalletCompleteData>(readJson(uri))
                .takeIf { it != IvyWalletCompleteData() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Not a backup")
            null
        }
    }

    suspend fun importBackupFile(
        backupFileUri: Uri,
        onProgress: suspend (progressPercent: Double) -> Unit
    ): ImportResult = withContext(dispatchersProvider.io) {
        return@withContext try {
            importJson(readJson(backupFileUri, onProgress), onProgress)
        } catch (e: Exception) {
            Timber.e("Import error: $e")
            ImportResult(
                rowsFound = 0,
                transactionsImported = 0,
                accountsImported = 0,
                categoriesImported = 0,
                failedRows = persistentListOf()
            )
        }
    }

    private suspend fun readJson(
        backupFileUri: Uri,
        onProgress: suspend (progressPercent: Double) -> Unit = {}
    ): String = try {
        extractAndReadBackupZip(backupFileUri, onProgress)
    } catch (e: Exception) {
        fileSystem.read(backupFileUri, Charsets.UTF_16).getOrNull()
    } ?: ""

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
        val data = json.decodeFromString<IvyWalletCompleteData>(jsonString)
        // Version 2.0 offers no way back from an import
        restore(data, onProgress).file.delete()

        val transactionsCount = data.transactions.count { it.isListed() }
        return ImportResult(
            rowsFound = transactionsCount,
            transactionsImported = transactionsCount,
            accountsImported = data.accounts.size,
            categoriesImported = data.categories.size,
            failedRows = persistentListOf()
        )
    }

    private fun TransactionEntity.isListed(): Boolean = !isDeleted && !TransactionId(id).isOpening

    /**
     * Writes [data] over what is there, all of it or nothing. The data from before is kept in the
     * cache, for [undoRestore].
     */
    @Suppress("TooGenericExceptionCaught")
    suspend fun restore(
        data: IvyWalletCompleteData,
        onProgress: suspend (progressPercent: Double) -> Unit = {},
    ): RestoreUndo = withContext(dispatchersProvider.io) {
        val incoming = onExistingRows(data)
        val before = backupData().copy(sharedPrefs = currentPrefs())
        val file = createJsonDataFile(json.encodeToString(before))
        onProgress(0.4)
        try {
            val restoredIds = insertDataToDb(completeData = incoming, onProgress = onProgress)
            onProgress(1.0)
            val known = before.transactions.filter { it.isListed() }.map { it.id }.toSet()
            RestoreUndo(
                file = file,
                addedTransactions = incoming.transactions.count { it.isListed() && it.id !in known },
                restoredIds = restoredIds,
            )
        } catch (e: Throwable) {
            file.delete()
            throw e
        }
    }

    /**
     * Takes back what [restore] wrote: the rows it brought are deleted, the ones it wrote over get
     * their old values again. What was created after it stays.
     */
    suspend fun undoRestore(undo: RestoreUndo) {
        withContext(dispatchersProvider.io + NonCancellable) {
            val before = json.decodeFromString<IvyWalletCompleteData>(
                undo.file.readText(Charsets.UTF_16)
            )
            databaseTransaction.run { revertDb(before, undo.restoredIds) }

            invalidateMemos()
            (RestoredPrefs - before.sharedPrefs.keys).forEach(sharedPrefs::remove)
            putPrefs(before.sharedPrefs)
            sharedPrefs.remove(SharedPrefs.BUDGET_ALERTS_SEEN)

            dataObserver.post(DataWriteEvent.AllDataChange)
            undo.file.delete()
        }
    }

    /**
     * The preferences a restore can change, as far as they exist now: an undo puts back these and
     * removes the rest. Not [getSharedPrefsData], which fills in the missing ones.
     */
    private fun currentPrefs(): HashMap<String, String> = HashMap(
        RestoredPrefs.filter(sharedPrefs::has).associateWith { key ->
            when (key) {
                in BooleanPrefs -> sharedPrefs.getBoolean(key, false).toString()
                in IntPrefs -> sharedPrefs.getInt(key, 0).toString()
                else -> sharedPrefs.getString(key, "").orEmpty()
            }
        }
    )

    /** Accounts and categories of the same name keep the id they have here. */
    private suspend fun onExistingRows(data: IvyWalletCompleteData): IvyWalletCompleteData {
        val replacementPairs = getReplacementPairs(data)
        val replaced = if (replacementPairs.isEmpty()) {
            data
        } else {
            val text = replacementPairs.fold(json.encodeToString(data)) { text, (from, to) ->
                text.replace(from.toString(), to.toString())
            }
            json.decodeFromString<IvyWalletCompleteData>(text)
        }
        return replaced.copy(transactions = replaced.transactions.withOneOpeningPerAccount())
    }

    /**
     * The id of an opening balance comes from the account, so that an account never has two. A file
     * which went through version 2.0 can bring two: their sum leaves the balance as it was.
     */
    private fun List<TransactionEntity>.withOneOpeningPerAccount(): List<TransactionEntity> {
        val (openings, others) = partition { TransactionId(it.id).isOpening }
        return others + openings.filterNot { it.isDeleted }
            .groupBy { it.accountId }
            .map { (accountId, rows) ->
                sumOfOpenings(rows).copy(id = openingId(AccountId(accountId)).value)
            }
    }

    private fun sumOfOpenings(rows: List<TransactionEntity>): TransactionEntity {
        if (rows.size == 1) return rows.single()
        val total = rows.sumOf {
            val amount = it.amount.toBigDecimal()
            if (it.type == TransactionType.EXPENSE) amount.negate() else amount
        }
        return rows.minBy { it.dateTime ?: Instant.MAX }.copy(
            type = if (total.signum() < 0) TransactionType.EXPENSE else TransactionType.INCOME,
            amount = total.abs().toDouble(),
        )
    }

    private suspend fun insertDataToDb(
        completeData: IvyWalletCompleteData,
        onProgress: suspend (progressPercent: Double) -> Unit = {}
    ): Map<String, List<String>> {
        // Leaving the screen must not separate a saved database from its memos and preferences
        return withContext(dispatchersProvider.io + NonCancellable) {
            var restoredIds = emptyMap<String, List<String>>()
            databaseTransaction.run { restoredIds = saveToDb(completeData, onProgress) }

            invalidateMemos()

            putPrefs(
                completeData.sharedPrefs.withNotifications() + mapOf(
                    SharedPrefs.INTRO_PICK_PENDING to "false",
                    SharedPrefs.ACCOUNTS_WITHOUT_BALANCE to "",
                )
            )
            // An older backup has AMOLED as a theme, which saveToDb stores as dark
            if (completeData.settings.any { it.theme == Theme.AMOLED_DARK }) {
                sharedPrefs.putBoolean(SharedPrefs.AMOLED_DARK_MODE, true)
            }
            // The budgets that came with the backup are recorded by the next check, not announced
            sharedPrefs.remove(SharedPrefs.BUDGET_ALERTS_SEEN)

            dataObserver.post(DataWriteEvent.AllDataChange)
            onProgress(0.9)
            restoredIds
        }
    }

    private suspend fun invalidateMemos() {
        accountRepository.invalidateMemo()
        categoryRepository.invalidateMemo()
        tagRepository.invalidateMemo()
    }

    /** A backup of version 2.0 has one switch for what are four now. */
    private fun Map<String, String>.withNotifications(): Map<String, String> {
        val old = this[SharedPrefs.SHOW_NOTIFICATIONS]
        val switches = NotificationKeys.mapNotNull { key ->
            (this[key] ?: old)?.let { key to it }
        }.toMap()
        if (switches.isEmpty()) return this
        val any = switches.values.any { it.toBoolean() }
        return this + switches + (SharedPrefs.SHOW_NOTIFICATIONS to any.toString())
    }

    private fun putPrefs(prefs: Map<String, String>) {
        prefs.forEach { (key, value) ->
            when (key) {
                in BooleanPrefs -> sharedPrefs.putBoolean(key, value.toBoolean())
                in IntPrefs -> value.toIntOrNull()?.let { sharedPrefs.putInt(key, it) }
                in StringPrefs -> sharedPrefs.putString(key, value)
            }
        }
    }

    /**
     * Writes with the DAOs only: a repository would memoize and announce rows that can still be
     * rolled back, and waiting for its lock inside the transaction can deadlock.
     */
    private suspend fun saveToDb(
        completeData: IvyWalletCompleteData,
        onProgress: suspend (progressPercent: Double) -> Unit
    ): Map<String, List<String>> {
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
        val goals = completeData.savingsGoals.filter { it.accountId in accountIds }
        savingsGoalWriter.saveMany(goals)
        // And a template would record an entry on an account that does not exist
        val templates = completeData.transactionTemplates.filter {
            it.accountId in accountIds && (it.toAccountId == null || it.toAccountId in accountIds)
        }
        transactionTemplateWriter.saveMany(templates)
        budgetWriter.saveMany(completeData.budgets)
        categoryWriter.saveMany(completeData.categories)
        onProgress(0.7)

        loanWriter.saveMany(completeData.loans)
        loanRecordWriter.saveMany(completeData.loanRecords)
        onProgress(0.8)

        tagsWriter.save(completeData.tags)
        tagAssociationWriter.save(completeData.tagAssociations)
        plannedPaymentRuleWriter.saveMany(completeData.plannedPaymentRules)

        return mapOf(
            ACCOUNTS to accounts.map { it.id.toString() },
            BUDGETS to completeData.budgets.map { it.id.toString() },
            CATEGORIES to completeData.categories.map { it.id.toString() },
            LOAN_RECORDS to completeData.loanRecords.map { it.id.toString() },
            LOANS to completeData.loans.map { it.id.toString() },
            PLANNED_PAYMENT_RULES to completeData.plannedPaymentRules.map { it.id.toString() },
            TRANSACTIONS to completeData.transactions.map { it.id.toString() },
            TAGS to completeData.tags.map { it.id.toString() },
            TAG_ASSOCIATIONS to completeData.tagAssociations.map { it.key() },
            SAVINGS_GOALS to goals.map { it.id.toString() },
            TRANSACTION_TEMPLATES to templates.map { it.id.toString() },
        )
    }

    private suspend fun revertDb(
        before: IvyWalletCompleteData,
        restored: Map<String, List<String>>,
    ) {
        settingsWriter.deleteAll()
        settingsWriter.saveMany(before.settings)

        revert(
            restored = restored[TRANSACTIONS],
            before = before.transactions,
            key = { it.id.toString() },
            delete = { ids ->
                ids.chunked(TagRepository.MAX_SQL_LITE_QUERY_SIZE).forEach { chunk ->
                    transactionWriter.deleteByIds(chunk.map(UUID::fromString))
                }
            },
            write = transactionWriter::saveMany,
        )
        revert(
            restored = restored[ACCOUNTS],
            before = before.accounts,
            key = { it.id.toString() },
            delete = { ids -> ids.forEach { accountWriter.deleteById(UUID.fromString(it)) } },
            write = accountWriter::saveMany,
        )
        revert(
            restored = restored[CATEGORIES],
            before = before.categories,
            key = { it.id.toString() },
            delete = { ids -> ids.forEach { categoryWriter.deleteById(UUID.fromString(it)) } },
            write = categoryWriter::saveMany,
        )
        revert(
            restored = restored[BUDGETS],
            before = before.budgets,
            key = { it.id.toString() },
            delete = { ids -> ids.forEach { budgetWriter.deleteById(UUID.fromString(it)) } },
            write = budgetWriter::saveMany,
        )
        revert(
            restored = restored[LOANS],
            before = before.loans,
            key = { it.id.toString() },
            delete = { ids -> ids.forEach { loanWriter.deleteById(UUID.fromString(it)) } },
            write = loanWriter::saveMany,
        )
        revert(
            restored = restored[LOAN_RECORDS],
            before = before.loanRecords,
            key = { it.id.toString() },
            delete = { ids -> ids.forEach { loanRecordWriter.deleteById(UUID.fromString(it)) } },
            write = loanRecordWriter::saveMany,
        )
        revert(
            restored = restored[PLANNED_PAYMENT_RULES],
            before = before.plannedPaymentRules,
            key = { it.id.toString() },
            delete = { ids ->
                ids.forEach { plannedPaymentRuleWriter.deleteById(UUID.fromString(it)) }
            },
            write = plannedPaymentRuleWriter::saveMany,
        )
        revert(
            restored = restored[SAVINGS_GOALS],
            before = before.savingsGoals,
            key = { it.id.toString() },
            delete = { ids -> ids.forEach { savingsGoalWriter.deleteById(UUID.fromString(it)) } },
            write = savingsGoalWriter::saveMany,
        )
        revert(
            restored = restored[TRANSACTION_TEMPLATES],
            before = before.transactionTemplates,
            key = { it.id.toString() },
            delete = { ids ->
                ids.forEach { transactionTemplateWriter.deleteById(UUID.fromString(it)) }
            },
            write = transactionTemplateWriter::saveMany,
        )
        revert(
            restored = restored[TAGS],
            before = before.tags,
            key = { it.id.toString() },
            delete = { ids -> ids.forEach { tagsWriter.deleteById(UUID.fromString(it)) } },
            write = { tagsWriter.save(it) },
        )
        revert(
            restored = restored[TAG_ASSOCIATIONS],
            before = before.tagAssociations,
            key = { it.key() },
            delete = { keys ->
                keys.forEach { key ->
                    val (tagId, associatedId) = key.split(' ').map(UUID::fromString)
                    tagAssociationWriter.deleteId(tagId = tagId, associatedId = associatedId)
                }
            },
            write = { tagAssociationWriter.save(it) },
        )
    }

    private suspend fun <T> revert(
        restored: List<String>?,
        before: List<T>,
        key: (T) -> String,
        delete: suspend (List<String>) -> Unit,
        write: suspend (List<T>) -> Unit,
    ) {
        val ids = restored.orEmpty().toSet()
        val overwritten = before.filter { key(it) in ids }
        delete((ids - overwritten.map(key).toSet()).toList())
        write(overwritten)
    }

    private fun TagAssociationEntity.key(): String = "$tagId $associatedId"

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

    private companion object {
        val NotificationKeys = listOf(
            SharedPrefs.NOTIF_DAILY,
            SharedPrefs.NOTIF_BILLS,
            SharedPrefs.NOTIF_BUDGET,
            SharedPrefs.NOTIF_BACKUP,
        )

        // The preferences a restore writes, by their type
        val BooleanPrefs = NotificationKeys + listOf(
            SharedPrefs.SHOW_NOTIFICATIONS,
            SharedPrefs.APP_LOCK_ENABLED,
            SharedPrefs.HIDE_CURRENT_BALANCE,
            SharedPrefs.HIDE_TOTAL_BALANCE,
            SharedPrefs.HIDE_ACCOUNT_BALANCES,
            SharedPrefs.TRANSFERS_AS_INCOME_EXPENSE,
            SharedPrefs.AMOLED_DARK_MODE,
            SharedPrefs.ACCOUNTS_OWN_ORDER,
            SharedPrefs.INTRO_PICK_PENDING,
        )
        val IntPrefs = listOf(SharedPrefs.START_DATE_OF_MONTH, SharedPrefs.NOTIF_DAILY_MINUTE)
        val StringPrefs = listOf(SharedPrefs.RATES_LIST, SharedPrefs.ACCOUNTS_WITHOUT_BALANCE)
        val RestoredPrefs = (BooleanPrefs + IntPrefs + StringPrefs).toSet()

        // The tables, as RestoreUndo names them
        const val ACCOUNTS = "accounts"
        const val BUDGETS = "budgets"
        const val CATEGORIES = "categories"
        const val LOAN_RECORDS = "loan_records"
        const val LOANS = "loans"
        const val PLANNED_PAYMENT_RULES = "planned_payment_rules"
        const val TRANSACTIONS = "transactions"
        const val TAGS = "tags"
        const val TAG_ASSOCIATIONS = "tags_association"
        const val SAVINGS_GOALS = "savings_goals"
        const val TRANSACTION_TEMPLATES = "transaction_templates"
    }
}
