package com.ivy.search

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.ui.kit.frame.rememberKitScroll
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitOpen
import com.ivy.ui.testing.kit.KitShot
import org.junit.Test
import org.junit.runner.RunWith

/** The pictures of layar/cari.md. */
@RunWith(TestParameterInjector::class)
class CariShot : KitShot() {
    @Test
    fun cari(@TestParameter("L", "D", "K") frame: KitFrame): Unit = search("cari", frame)

    @Test
    fun hasil(@TestParameter("L", "D", "K") frame: KitFrame): Unit = search("cari-hasil", frame, "kopi")

    @Test
    fun catatan(): Unit = search("cari-catatan", KitFrame.L, "raka", SearchFixture.withNote())

    @Test
    fun jumlah(): Unit = search("cari-jumlah", KitFrame.L, "24.000")

    @Test
    fun transfer(): Unit = search("cari-transfer", KitFrame.L, "transfer")

    @Test
    fun lagi(): Unit = shot("cari-lagi", KitFrame.L) {
        val state = SearchFixture.state("kopi")
        val days = checkNotNull(state.result).days
        // "Lihat lagi" follows the count, the days and their rows
        val last = 1 + days.size + days.sumOf { it.rows.size }
        val scroll = rememberKitScroll()
        // Only once the bars are there: before them the page is taller, and the list would stop short.
        // The blur of the bar does not fade in within the one frame of a snapshot.
        if (WindowInsets.statusBars.getTop(LocalDensity.current) > 0) {
            scroll.requestScrollToItem(last, -with(LocalDensity.current) { LastItemTop.roundToPx() })
        }
        Page("kopi", state, scroll)
    }

    @Test
    fun tidakAda(@TestParameter("L", "D") frame: KitFrame): Unit = search("cari-tidak-ada", frame, "boba")

    @Test
    fun tanpaRiwayat(): Unit =
        shot("cari-tanpa-riwayat", KitFrame.L) { Page("", SearchFixture.state(recent = emptyList())) }

    @Test
    fun kosong(): Unit = shot("cari-kosong", KitFrame.L) {
        Page("", SearchFixture.state(docs = emptyList(), recent = emptyList(), isNewApp = true))
    }

    @Test
    fun hide(): Unit = search("cari-hide", KitFrame.L, "kopi", open = KitOpen(hidesAmounts = true))

    private fun search(
        picture: String,
        frame: KitFrame,
        query: String = "",
        docs: List<SearchDoc> = SearchFixture.index(),
        open: KitOpen = KitOpen(),
    ) {
        val state = SearchFixture.state(query, docs)
        shot(picture, frame, open = open) { Page(query, state) }
    }

    @Composable
    private fun Page(query: String, state: SearchState, scroll: LazyListState = rememberKitScroll()) {
        SearchUi(
            scroll = scroll,
            query = query,
            state = state,
            onQuery = {},
            actions = SearchActions(
                onBack = {},
                onRemember = {},
                onForget = {},
                onMore = {},
                onOpen = {},
                onFirst = {},
            ),
        )
    }

    private companion object {
        /** How far below the bar "Lihat lagi" stands in the picture. */
        val LastItemTop = 608.dp
    }
}
