package com.ivy.search

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.viewModelScope
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.time.TimeProvider
import com.ivy.data.DataObserver
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.TagRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.domain.features.Features
import com.ivy.domain.money.MoneyContextUseCase
import com.ivy.legacy.domain.action.category.SortedCategoriesAct
import com.ivy.ui.ComposeViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber

private const val RecentKept = 5

/** Reads everything once when the screen shows or the data changes, then only filters what it has. */
@Stable
@HiltViewModel
class SearchViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val transactionRepository: TransactionRepository,
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val tagRepository: TagRepository,
    private val sortedCategories: SortedCategoriesAct,
    private val moneyContext: MoneyContextUseCase,
    private val timeProvider: TimeProvider,
    private val prefs: SharedPrefs,
    private val dataObserver: DataObserver,
    private val features: Features,
) : ComposeViewModel<SearchState, SearchEvent>() {

    private val baseCurrency = mutableStateOf("")
    private val chips = mutableStateOf<ImmutableList<String>?>(null)
    private val recent = mutableStateOf<ImmutableList<String>>(persistentListOf())
    private val isNewApp = mutableStateOf(false)
    private val result = mutableStateOf<SearchResult?>(null)
    private val failures = mutableIntStateOf(0)

    private var words: SearchWords? = null
    private var index: List<SearchDoc>? = null
    private var query = ""
    private var limit = PageRows
    private var reading: Job? = null
    private var searching: Job? = null

    @Composable
    override fun uiState(): SearchState {
        LaunchedEffect(Unit) {
            dataObserver.writeEvents.collect { read() }
        }

        return SearchState(
            baseCurrency = baseCurrency.value,
            chips = chips.value,
            recent = recent.value,
            isNewApp = isNewApp.value,
            result = result.value,
            failures = failures.intValue,
        )
    }

    override fun onEvent(event: SearchEvent) {
        when (event) {
            is SearchEvent.Show -> show(event)
            is SearchEvent.Type -> type(event.query)
            is SearchEvent.Remember -> remember(event.query)
            SearchEvent.ForgetRecent -> save(emptyList())
            SearchEvent.ShowMore -> showMore()
            SearchEvent.Retry -> read()
        }
    }

    private fun show(event: SearchEvent.Show) {
        words = event.words
        recent.value = savedRecent().toImmutableList()
        // The view model outlives the screen: a new screen must not start with the results of the last one
        if (event.query != query) {
            result.value = null
            type(event.query)
        }
        read()
    }

    private fun type(typed: String) {
        if (typed == query) return
        query = typed
        limit = PageRows
        if (typed.isBlank()) {
            searching?.cancel()
            result.value = null
        } else {
            search()
        }
    }

    private fun showMore() {
        val shown = result.value?.days?.sumOf { it.rows.size } ?: return
        limit = shown + PageRows
        search()
    }

    private fun search() {
        val docs = index ?: return
        val typed = query
        val rows = limit
        // A slower search of an older query must not overwrite this one
        searching?.cancel()
        searching = viewModelScope.launch {
            result.value = withContext(Dispatchers.Default) { searchResult(docs, typed, rows) }
        }
    }

    @Suppress("TooGenericExceptionCaught")
    private fun read() {
        val words = words ?: return
        reading?.cancel()
        reading = viewModelScope.launch {
            try {
                readAll(words)
                search()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                Timber.e(e, "Cannot search")
                failures.intValue++
            }
        }
    }

    private suspend fun readAll(words: SearchWords) {
        val money = moneyContext()
        val colored = features.showAccountColorsInTransactions.isEnabled(context)
        val docs = withContext(Dispatchers.IO) {
            val books = SearchBooks(
                accounts = accountRepository.findAll().associateBy { it.id },
                categories = categoryRepository.findAll().associateBy { it.id },
                tags = tagRepository.findAll().associateBy { it.id },
                zone = timeProvider.getZoneId(),
                colored = colored,
                toBase = money.toBase,
            )
            searchIndex(transactionRepository.findAll(), books, words)
        }
        index = docs
        chips.value = sortedCategories(null).map { it.name.value }.toImmutableList()
        baseCurrency.value = money.base.code
        isNewApp.value = docs.isEmpty()
    }

    private fun remember(typed: String) {
        val newest = typed.trim()
        if (newest.isEmpty()) return
        save((listOf(newest) + savedRecent().filterNot { it.equals(newest, ignoreCase = true) }).take(RecentKept))
    }

    private fun savedRecent(): List<String> = runCatching {
        Json.decodeFromString<List<String>>(prefs.getString(SharedPrefs.RECENT_SEARCHES, "[]") ?: "[]")
    }.getOrDefault(emptyList())

    private fun save(queries: List<String>) {
        prefs.putString(SharedPrefs.RECENT_SEARCHES, Json.encodeToString(queries))
        recent.value = queries.toImmutableList()
    }
}
