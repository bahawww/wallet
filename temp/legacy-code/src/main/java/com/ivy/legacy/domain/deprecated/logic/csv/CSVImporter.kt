package com.ivy.legacy.domain.deprecated.logic.csv

import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.toArgb
import arrow.core.raise.either
import com.ivy.base.legacy.Transaction
import com.ivy.base.parseDecimal
import com.ivy.base.model.TransactionType
import com.ivy.base.time.TimeConverter
import com.ivy.data.backup.CSVRow
import com.ivy.data.backup.ImportResult
import com.ivy.data.db.dao.read.AccountDao
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.db.dao.read.TransactionDao
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.IconAsset
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.CurrencyRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.data.repository.mapper.TransactionMapper
import com.ivy.design.IVY_COLOR_PICKER_COLORS_FREE
import com.ivy.design.l0_system.Green
import com.ivy.design.l0_system.IvyDark
import com.ivy.legacy.datamodel.Account as LegacyAccount
import com.ivy.legacy.datamodel.temp.toLegacyDomain
import com.ivy.legacy.datamodel.toEntity
import com.ivy.legacy.utils.toLowerCaseLocal
import com.ivy.wallet.domain.data.IvyCurrency
import com.ivy.wallet.domain.deprecated.logic.csv.model.RowMapping
import com.ivy.wallet.domain.pure.util.nextOrderNum
import com.opencsv.CSVParserBuilder
import com.opencsv.CSVReaderBuilder
import com.opencsv.ICSVParser
import com.opencsv.validators.LineValidator
import com.opencsv.validators.RowValidator
import java.io.StringReader
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID
import javax.inject.Inject
import kotlin.math.absoluteValue
import kotlinx.collections.immutable.toImmutableList
import timber.log.Timber

class CSVImporter @Inject constructor(
    private val settingsDao: SettingsDao,
    private val transactionDao: TransactionDao,
    private val accountDao: AccountDao,
    private val categoryRepository: CategoryRepository,
    private val transactionRepository: TransactionRepository,
    private val transactionMapper: TransactionMapper,
    private val accountRepository: AccountRepository,
    private val currencyRepository: CurrencyRepository,
    private val timeConverter: TimeConverter,
) {

    lateinit var accounts: List<LegacyAccount>
    lateinit var categories: List<Category>

    private var newCategoryColorIndex = 0
    private var newAccountColorIndex = 0
    private var dateTimePatterns = supportedDateTimePatterns
    private var dateOnlyPatterns = supportedDateOnlyPatterns

    suspend fun import(
        csv: String,
        rowMapping: RowMapping,
        onProgress: suspend (progressPercent: Double) -> Unit,
    ): ImportResult {
        val csvReader = CSVReaderBuilder(StringReader(csv))
            .withSkipLines(1)
            // RFC 4180: a backslash is an ordinary character
            .withCSVParser(CSVParserBuilder().withEscapeChar(ICSVParser.NULL_CHARACTER).build())
            .withLineValidator(object : LineValidator {
                override fun isValid(line: String?): Boolean {
                    return true
                }

                override fun validate(line: String?) {
                    // do nothing
                }
            })
            .withRowValidator(object : RowValidator {
                override fun isValid(row: Array<out String>?): Boolean {
                    return true
                }

                override fun validate(row: Array<out String>?) {
                    // do nothing
                }
            })
            .build()

        val rows = csvReader.readAll()
            .map { it.toList() }
        val rowsCount = rows.size

        // 01/05 is ambiguous alone, but 01/13 in the same file tells the order of day and month
        val dates = rows.mapNotNull { it.dateString(rowMapping)?.takeIf(String::isNotBlank) }
        dateTimePatterns = supportedDateTimePatterns.fittingFirst(dates) { parseDateTime(it) }
        dateOnlyPatterns = supportedDateOnlyPatterns.fittingFirst(dates) { parseDateOnly(it) }

        newCategoryColorIndex = 0
        newAccountColorIndex = 0

        accounts = accountDao.findAll().map { it.toLegacyDomain() }
        val initialAccountsCount = accounts.size

        categories = categoryRepository.findAll()
        val initialCategoriesCount = categories.size

        val baseCurrency = settingsDao.findFirst().currency

        val failedRows = mutableListOf<CSVRow>()
        var duplicateRows = 0
        val idsInFile = mutableSetOf<UUID>()

        // Some importers require postprocessing transactions
        // Example: Financisto separates in and out transfers
        val joinResult = rowMapping.joinTransactions(
            rows.mapIndexedNotNull { index, row ->
                val progressPercent = if (rowsCount > 0) {
                    index / rowsCount.toDouble()
                } else {
                    0.0
                }
                onProgress(progressPercent / 2)

                // Checked before mapping, so a skipped row creates no account or category
                val rowId = parseId(row.extract(rowMapping.id))
                if (rowId != null &&
                    (!idsInFile.add(rowId) || transactionDao.findById(rowId) != null)
                ) {
                    duplicateRows++
                    return@mapIndexedNotNull null
                }

                val transaction = mapToTransaction(
                    baseCurrency = baseCurrency,
                    row = row,
                    rowMapping = rowMapping
                )

                if (transaction == null) {
                    failedRows.add(
                        CSVRow(
                            index = index + 2, // + 1 because we skip Header and +1 because they don't start from zero
                            content = row
                        )
                    )
                }
                transaction
            }
        )

        val transactions = joinResult.transactions
        var savedCount = 0

        for ((index, transaction) in transactions.withIndex()) {
            val progressPercent = if (rowsCount > 0) {
                index / transactions.size.toDouble()
            } else {
                0.0
            }
            onProgress(0.5 + progressPercent / 2)
            with(transactionMapper) {
                transaction.toEntity().toDomain().getOrNull()?.let {
                    transactionRepository.save(it)
                    savedCount++
                }
            }
        }

        return ImportResult(
            rowsFound = rowsCount - joinResult.mergedCount,
            transactionsImported = savedCount,
            accountsImported = accounts.size - initialAccountsCount,
            categoriesImported = categories.size - initialCategoriesCount,
            failedRows = failedRows.toImmutableList(),
            duplicateRows = duplicateRows
        )
    }

    private suspend fun mapToTransaction(
        baseCurrency: String,
        row: List<String>,
        rowMapping: RowMapping
    ): Transaction? {
        val type = mapType(
            row = row,
            rowMapping = rowMapping
        ) ?: return null

        val toAccount = if (type == TransactionType.TRANSFER) {
            mapAccount(
                baseCurrency = baseCurrency,
                accountNameString = row.extract(rowMapping.toAccount)?.trim(),
                currencyRawString = row.extract(rowMapping.toAccountCurrency),
                color = row.extract(rowMapping.toAccountColor)?.toIntOrNull(),
                icon = row.extract(rowMapping.toAccountIcon),
                orderNum = row.extract(rowMapping.toAccountOrderNum)?.toDoubleOrNull()
            )
        } else {
            null
        }

        val csvAmount = if (type != TransactionType.TRANSFER) {
            mapAmount(row.extract(rowMapping.amount))
        } else {
            mapAmount(row.extract(rowMapping.transferAmount))
        } ?: return null
        val amount = csvAmount.absoluteValue

        if (amount <= 0) {
            // Cannot save transactions with zero amount
            return null
        }

        val toAmount = if (type == TransactionType.TRANSFER) {
            mapAmount(row.extract(rowMapping.toAmount))
        } else {
            null
        }

        val dateTime = mapDate(
            rowMapping = rowMapping,
            dateString = row.dateString(rowMapping)
        )
        val dueDate = mapDate(
            rowMapping = rowMapping,
            dateString = row.extract(rowMapping.dueDate)
        )
        val unreadableDate = dateTime == null && !row.extract(rowMapping.date).isNullOrBlank() ||
            dueDate == null && !row.extract(rowMapping.dueDate).isNullOrBlank()
        if (unreadableDate || dateTime == null && dueDate == null) {
            // Cannot save transactions without a readable date
            return null
        }

        val account = mapAccount(
            baseCurrency = baseCurrency,
            accountNameString = row.extract(rowMapping.account)?.trim(),
            currencyRawString = row.extract(rowMapping.accountCurrency),
            color = row.extract(rowMapping.accountColor)?.toIntOrNull(),
            icon = row.extract(rowMapping.accountIcon),
            orderNum = row.extract(rowMapping.accountOrderNum)?.toDoubleOrNull()
        ) ?: return null

        val category = mapCategory(
            categoryNameString = row.extract(rowMapping.category)?.trim(),
            color = row.extract(rowMapping.categoryColor)?.toIntOrNull(),
            icon = row.extract(rowMapping.categoryIcon),
            orderNum = row.extract(rowMapping.categoryOrderNum)?.toDoubleOrNull()
        )
        val title = row.extract(rowMapping.title)
        val description = row.extract(rowMapping.description)
        val id = parseId(row.extract(rowMapping.id)) ?: UUID.randomUUID()

        return rowMapping.transformTransaction(
            Transaction(
                id = id,
                type = type,
                amount = amount.toBigDecimal(),
                accountId = account.id,
                toAccountId = toAccount?.id,
                toAmount = toAmount?.toBigDecimal() ?: amount.toBigDecimal(),
                dateTime = with(timeConverter) { dateTime?.toUTC() },
                dueDate = with(timeConverter) { dueDate?.toUTC() },
                categoryId = category?.id?.value,
                title = title,
                description = description
            ),
            category,
            csvAmount
        )
    }

    private fun mapType(
        row: List<String>,
        rowMapping: RowMapping
    ): TransactionType? {
        // Return Expense for intentionally set Type mapping to null
        // Example: Fortune City
        if (rowMapping.type == null) return TransactionType.EXPENSE

        val type = row.extract(rowMapping.type) ?: return null
        // default is expense as some apps only declare transfers
        if (type.isBlank()) return TransactionType.EXPENSE

        return when {
            type.contains("income", ignoreCase = true) -> TransactionType.INCOME
            type.contains("expense", ignoreCase = true) -> TransactionType.EXPENSE
            type.contains("transfer", ignoreCase = true) -> TransactionType.TRANSFER
            else -> {
                // Default to Expense because Financisto messed up its CSV Export
                // and mixes it with another (ignored) column
                if (rowMapping.defaultTypeToExpense) TransactionType.EXPENSE else null
            }
        }
    }

    private fun mapAmount(amount: String?): Double? {
        if (amount == null || amount.isBlank()) return null

        return amount.parseDecimal()
    }

    private fun mapDate(
        rowMapping: RowMapping,
        dateString: String?
    ): LocalDateTime? {
        if (dateString == null || dateString.isBlank()) return null

        if (rowMapping.dateOnlyFormat != null) {
            try {
                return dateString.parseDateOnly(rowMapping.dateOnlyFormat)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        if (rowMapping.dateTimeFormat != null) {
            try {
                return dateString.parseDateTime(rowMapping.dateTimeFormat)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        for (pattern in dateTimePatterns) {
            try {
                return dateString.parseDateTime(dateTimeFormat = pattern)
            } catch (e: Exception) {
            }
        }

        for (pattern in dateOnlyPatterns) {
            try {
                return dateString.parseDateOnly(dateFormat = pattern)
            } catch (e: Exception) {
            }
        }

        val isoFormats = listOf(
            DateTimeFormatter.ISO_DATE_TIME,
            DateTimeFormatter.ISO_INSTANT,
            DateTimeFormatter.ISO_LOCAL_DATE_TIME,
            DateTimeFormatter.ISO_OFFSET_DATE_TIME,
            DateTimeFormatter.ISO_ZONED_DATE_TIME,
            DateTimeFormatter.RFC_1123_DATE_TIME
        )

        for (format in isoFormats) {
            try {
                val parsedDate = LocalDateTime.parse(dateString, format)
                if (parsedDate != null) {
                    return parsedDate
                }
            } catch (e: Exception) {
            }
        }

        Timber.e("Import: Cannot parse $dateString")
        return null
    }

    private fun List<String>.dateString(rowMapping: RowMapping): String? =
        if (rowMapping.timeOnly != null) {
            // date and time are separated in csv, join them with space
            extract(rowMapping.date) + " " + extract(rowMapping.timeOnly)
        } else {
            extract(rowMapping.date)
        }

    private fun List<String>.fittingFirst(
        dates: List<String>,
        parse: String.(pattern: String) -> LocalDateTime
    ): List<String> {
        val (fitting, others) = partition { pattern ->
            dates.all { date -> runCatching { date.parse(pattern) }.isSuccess }
        }
        return fitting + others
    }

    private fun String.parseDateOnly(
        dateFormat: String
    ): LocalDateTime {
        return LocalDate.parse(
            this,
            DateTimeFormatter.ofPattern(dateFormat)
        ).atTime(12, 0)
    }

    private fun String.parseDateTime(
        dateTimeFormat: String
    ): LocalDateTime {
        return LocalDateTime.parse(
            this,
            DateTimeFormatter.ofPattern(dateTimeFormat)
        )
    }

    @Suppress("ReturnCount")
    private suspend fun mapAccount(
        baseCurrency: String,
        accountNameString: String?,
        color: Int?,
        icon: String?,
        orderNum: Double?,
        currencyRawString: String?,
    ): LegacyAccount? {
        if (accountNameString == null || accountNameString.isBlank()) return null

        val existingAccount = accounts.firstOrNull {
            accountNameString.toLowerCaseLocal() == it.name.toLowerCaseLocal()
        }
        if (existingAccount != null) {
            return existingAccount
        }

        // create new account
        val colorArgb = color ?: when {
            accountNameString.toLowerCaseLocal().contains("cash") -> {
                Green
            }

            accountNameString.toLowerCaseLocal().contains("revolut") -> {
                IvyDark
            }

            else -> IVY_COLOR_PICKER_COLORS_FREE.getOrElse(newAccountColorIndex++) {
                newAccountColorIndex = 0
                IVY_COLOR_PICKER_COLORS_FREE.first()
            }
        }.toArgb()

        val newAccount = LegacyAccount(
            name = accountNameString,
            currency = mapCurrency(
                baseCurrency = baseCurrency,
                currencyCode = currencyRawString
            ),
            color = colorArgb,
            icon = icon,
            orderNum = orderNum ?: accountDao.findMaxOrderNum().nextOrderNum()
        )
        val domainAccount = newAccount.toDomainAccount(currencyRepository).getOrNull()
            ?: return null
        accountRepository.save(domainAccount)
        accounts = accountDao.findAll().map { it.toLegacyDomain() }

        return newAccount
    }

    private fun mapCurrency(
        baseCurrency: String,
        currencyCode: String?
    ): String {
        return try {
            if (currencyCode != null && currencyCode.isNotBlank()) {
                IvyCurrency.fromCode(currencyCode.trim().uppercase())?.code ?: baseCurrency
            } else {
                baseCurrency
            }
        } catch (e: Exception) {
            baseCurrency
        }
    }

    private suspend fun mapCategory(
        categoryNameString: String?,
        color: Int?,
        icon: String?,
        orderNum: Double?
    ): Category? {
        if (categoryNameString == null || categoryNameString.isBlank()) return null

        val existingCategory = categories.firstOrNull {
            categoryNameString.toLowerCaseLocal() == it.name.value.toLowerCaseLocal()
        }
        if (existingCategory != null) {
            return existingCategory
        }

        // create new category
        val colorArgb = color ?: IVY_COLOR_PICKER_COLORS_FREE.getOrElse(newCategoryColorIndex++) {
            newCategoryColorIndex = 0
            IVY_COLOR_PICKER_COLORS_FREE.first()
        }.toArgb()

        val newCategory: Category? = either {
            Category(
                name = NotBlankTrimmedString.from(categoryNameString).bind(),
                color = ColorInt(colorArgb),
                icon = icon?.let(IconAsset::from)?.getOrNull(),
                orderNum = orderNum ?: categoryRepository.findMaxOrderNum().nextOrderNum(),
                id = CategoryId(UUID.randomUUID()),
            )
        }.getOrNull()

        if (newCategory != null) {
            categoryRepository.save(newCategory)
            categories = categoryRepository.findAll()
        }

        return newCategory
    }

    private fun parseId(idString: String?): UUID? = try {
        idString?.trim()?.let(UUID::fromString)
    } catch (e: IllegalArgumentException) {
        null
    }

    private fun List<String>.extract(index: Int?): String? =
        index?.let { this.getOrNull(index) }

    private companion object {
        val supportedDateTimePatterns = listOf(
            "dd/MM/yyyy HH:mm",
            "dd/MM/yyyy HH:mm:ss",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-dd-MM HH:mm:ss",
            "yyyy/MM/dd HH:mm:ss",
            "MM/dd/yyyy HH:mm:ss",
            "dd/MM/yyyy h:mm a",

            // Fortune City Date variations with 24-h
            "d/M/yyyy HH:mm",
            "d/MM/yyyy HH:mm",
            "dd/M/yyyy HH:mm",
            "dd/MM/yyyy HH:mm",
            "M/d/yyyy HH:mm",
            "M/dd/yyyy HH:mm",
            "MM/d/yyyy HH:mm",
            "MM/dd/yyyy HH:mm",

            // Fortune City Date variations with 12-h (am/pm)
            "d/M/yyyy h:mm a",
            "d/MM/yyyy h:mm a",
            "dd/M/yyyy h:mm a",
            "dd/MM/yyyy h:mm a",
            "M/d/yyyy h:mm a",
            "M/dd/yyyy h:mm a",
            "MM/d/yyyy h:mm a",
            "MM/dd/yyyy h:mm a",

            // Fortune City Date with "-" variations with 24-h
            "d-M-yyyy HH:mm",
            "d-MM-yyyy HH:mm",
            "dd-M-yyyy HH:mm",
            "dd-MM-yyyy HH:mm",
            "M-d-yyyy HH:mm",
            "M-dd-yyyy HH:mm",
            "MM-d-yyyy HH:mm",
            "MM-dd-yyyy HH:mm",

            // Fortune City Date with "-" variations with 12-h (am/pm)
            "d-M-yyyy h:mm a",
            "d-MM-yyyy h:mm a",
            "dd-M-yyyy h:mm a",
            "dd-MM-yyyy h:mm a",
            "M-d-yyyy h:mm a",
            "M-dd-yyyy h:mm a",
            "MM-d-yyyy h:mm a",
            "MM-dd-yyyy h:mm a",

            // More Fortune City Date formats
            "dd-MM-yy H:mm",
            "dd-MM-yy HH:mm",
            "MM-dd-yy H:mm",
            "MM-dd-yy HH:mm",
        )

        val supportedDateOnlyPatterns = listOf(
            "MM/dd/yyyy",
            "yyyy-MM-dd",
            "yyyy/MM/dd",
            "dd/MM/yyyy",
            "d/M/yyyy",
            "M/d/yyyy",
            "d-M-yyyy",
        )
    }
}
