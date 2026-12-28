package com.ivy.wallet.domain.deprecated.logic

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.toArgb
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.legacy.Theme
import com.ivy.base.model.TransactionType
import com.ivy.data.db.DatabaseTransaction
import com.ivy.data.db.dao.read.AccountDao
import com.ivy.data.db.dao.read.CategoryDao
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.db.dao.write.WriteAccountDao
import com.ivy.data.db.dao.write.WriteCategoryDao
import com.ivy.data.db.dao.write.WriteSettingsDao
import com.ivy.data.db.entity.SettingsEntity
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.IconAsset
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.mapper.AccountMapper
import com.ivy.data.repository.mapper.CategoryMapper
import com.ivy.domain.usecase.exchange.SyncExchangeRatesUseCase
import com.ivy.wallet.domain.data.IvyCurrency
import com.ivy.ui.R
import com.ivy.ui.kit.kitCardColor
import com.ivy.wallet.domain.deprecated.logic.notification.TransactionReminderLogic
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject

/** A category that the intro suggests. [icon] is the name after `kit_cat_`. */
enum class IntroSuggestion(
    @StringRes val label: Int,
    private val iconName: String,
) {
    Food(R.string.k3_intro_cat_food, "makan"),
    Shopping(R.string.k3_intro_cat_shopping, "belanja"),
    Bills(R.string.k3_intro_cat_bills, "tagihan"),
    Transport(R.string.k3_intro_cat_transport, "transport"),
    Fun(R.string.k3_intro_cat_fun, "hiburan"),
    Salary(R.string.k3_intro_cat_salary, "gaji"),
    Groceries(R.string.k3_intro_cat_groceries, "shopping_cart"),
    Gifts(R.string.k3_intro_cat_gifts, "gift"),
    Health(R.string.k3_intro_cat_health, "first_aid_kit"),
    Investments(R.string.k3_intro_cat_investments, "trend_up"),
    Loans(R.string.k3_intro_cat_loans, "hand_coins"),
    Car(R.string.k3_intro_cat_car, "car"),
    Work(R.string.k3_intro_cat_work, "briefcase"),
    Home(R.string.k3_intro_cat_home, "house"),
    Restaurant(R.string.k3_intro_cat_restaurant, "bowl_steam"),
    Family(R.string.k3_intro_cat_family, "users_three"),
    Social(R.string.k3_intro_cat_social, "cheers"),
    OrderFood(R.string.k3_intro_cat_order_food, "hamburger"),
    Travel(R.string.k3_intro_cat_travel, "suitcase_rolling"),
    Gym(R.string.k3_intro_cat_gym, "barbell"),
    Courses(R.string.k3_intro_cat_courses, "chalkboard_teacher"),
    Clothes(R.string.k3_intro_cat_clothes, "t_shirt"),
    Beauty(R.string.k3_intro_cat_beauty, "hand_soap"),
    Education(R.string.k3_intro_cat_education, "graduation_cap"),
    Pets(R.string.k3_intro_cat_pets, "paw_print"),
    Sports(R.string.k3_intro_cat_sports, "soccer_ball");

    val icon: String get() = "kit_cat_$iconName"

    val type: TransactionType
        get() = if (this == Salary) TransactionType.INCOME else TransactionType.EXPENSE

    companion object {
        /** The first ones are chosen at the start. */
        const val Chosen = 6

        /** The gray of a category that the intro makes. */
        const val Color = 0xFF77777E.toInt()
    }
}

/** What the start of the app writes: the settings, and after "Mulai" one account and six categories. */
@Suppress("LongParameterList")
class PreloadDataLogic @Inject constructor(
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val accountDao: AccountDao,
    private val categoryDao: CategoryDao,
    private val accountWriter: WriteAccountDao,
    private val categoryWriter: WriteCategoryDao,
    private val accountMapper: AccountMapper,
    private val categoryMapper: CategoryMapper,
    private val settingsDao: SettingsDao,
    private val settingsWriter: WriteSettingsDao,
    private val databaseTransaction: DatabaseTransaction,
    private val sharedPrefs: SharedPrefs,
    private val transactionReminderLogic: TransactionReminderLogic,
    private val syncExchangeRatesUseCase: SyncExchangeRatesUseCase,
    @ApplicationContext
    private val context: Context,
) {
    /** Outlives the page that leaves when the intro is over. */
    private val background = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** The settings row, made here when there is none. */
    suspend fun ensureSettings(): SettingsEntity = withContext(Dispatchers.IO) {
        settingsDao.findAll().firstOrNull() ?: SettingsEntity(
            theme = Theme.AUTO,
            name = "",
            currency = IvyCurrency.getDefault().code,
            bufferAmount = DefaultBuffer,
        ).also { settingsWriter.save(it) }
    }

    /** "Mulai": only what is missing is made, what is there stays as it is. */
    suspend fun startEmpty() {
        val currency = ensureSettings().currency
        withContext(Dispatchers.IO) {
            var cash: UUID? = null
            databaseTransaction.run {
                if (accountDao.findAll().isEmpty()) cash = saveCash(currency)
                if (categoryDao.findAll().isEmpty()) saveCategories()
            }
            accountRepository.invalidateMemo()
            categoryRepository.invalidateMemo()
            cash?.let(::markWithoutBalance)
        }
        sharedPrefs.putBoolean(SharedPrefs.INTRO_PICK_PENDING, true)
        sharedPrefs.putBoolean(SharedPrefs.ONBOARDING_COMPLETED, true)
        finish()
    }

    /** After an import from the start page. */
    fun finishImport() {
        sharedPrefs.putBoolean(SharedPrefs.ONBOARDING_COMPLETED, true)
        finish()
    }

    private suspend fun saveCash(currency: String): UUID? {
        val name = context.getString(R.string.k3_common_cash)
        val account = Account(
            id = AccountId(UUID.randomUUID()),
            name = NotBlankTrimmedString.unsafe(name),
            asset = AssetCode.unsafe(currency),
            color = ColorInt(kitCardColor(name, 0).card.toArgb()),
            icon = IconAsset.unsafe(CashIcon),
            includeInBalance = true,
            orderNum = 0.0,
        )
        accountWriter.save(with(accountMapper) { account.toEntity() })
        return account.id.value
    }

    private suspend fun saveCategories() {
        IntroSuggestion.entries.take(IntroSuggestion.Chosen).forEachIndexed { index, suggestion ->
            val category = Category(
                id = CategoryId(UUID.randomUUID()),
                name = NotBlankTrimmedString.unsafe(context.getString(suggestion.label)),
                color = ColorInt(IntroSuggestion.Color),
                icon = IconAsset.unsafe(suggestion.icon),
                orderNum = index.toDouble(),
                type = suggestion.type,
            )
            categoryWriter.save(with(categoryMapper) { category.toEntity() })
        }
    }

    private fun markWithoutBalance(account: UUID) {
        val without = sharedPrefs.getString(SharedPrefs.ACCOUNTS_WITHOUT_BALANCE, "").orEmpty()
            .split(",")
            .filter { it.isNotEmpty() }
        val ids = (without + account.toString()).distinct().joinToString(",")
        sharedPrefs.putString(SharedPrefs.ACCOUNTS_WITHOUT_BALANCE, ids)
    }

    private fun finish() {
        background.launch {
            transactionReminderLogic.scheduleReminder()
            AssetCode.from(ensureSettings().currency)
                .onRight { syncExchangeRatesUseCase.sync(baseCurrency = it) }
        }
    }

    private companion object {
        const val DefaultBuffer = 1000.0
        const val CashIcon = "kit_cat_koin"
    }
}
