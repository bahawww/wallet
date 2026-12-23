package com.ivy.ui.testing

import androidx.compose.runtime.snapshots.Snapshot
import androidx.lifecycle.viewModelScope
import app.cash.molecule.RecompositionMode
import app.cash.molecule.launchMolecule
import app.cash.molecule.moleculeFlow
import app.cash.paparazzi.Paparazzi
import app.cash.turbine.test
import com.ivy.ui.ComposeViewModel
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import org.junit.Rule

open class ComposeViewModelTest {
    @get:Rule
    val paparazzi = Paparazzi()
}

/**
 * Runs a [ComposeViewModel] test simulation.
 * Compose runtime effects are executed [RecompositionMode.Immediate].
 * @param events pass the events that have occurred in your simulation
 * @param verify assert what's the expected state after all the events
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun <UiState, UiEvent> ComposeViewModel<UiState, UiEvent>.runTest(
    events: List<UiEvent> = emptyList(),
    verify: UiState.() -> Unit
) {
    try {
        Dispatchers.setMain(Dispatchers.Unconfined)
        val viewModel = this
        kotlinx.coroutines.test.runTest {
            moleculeFlow(mode = RecompositionMode.Immediate) {
                viewModel.uiState()
            }.test {
                events.onEach(viewModel::onEvent)
                verify(expectMostRecentItem())
                cancel()
            }
        }
    } finally {
        Dispatchers.resetMain()
    }
}

/**
 * Runs a [ComposeViewModel] on real dispatchers, for tests where work overlaps
 * or the result arrives later. Poll the passed state with Kotest's `eventually`.
 *
 * The background work ends before the composition closes: a state write that overlaps with
 * the closing can deadlock. A test that hangs anyway fails after [AsyncTestTimeoutSeconds].
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun <UiState, UiEvent> ComposeViewModel<UiState, UiEvent>.runAsyncTest(
    test: suspend (state: () -> UiState) -> Unit
) {
    val run = FutureTask {
        // Molecule is not thread-safe, so the composition stays on one thread
        val ui = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
        try {
            Dispatchers.setMain(Dispatchers.Unconfined)
            runBlocking {
                val scope = CoroutineScope(ui + Job())
                val states = withContext(ui) {
                    scope.launchMolecule(mode = RecompositionMode.Immediate) { uiState() }
                }
                try {
                    test {
                        runBlocking(ui) {
                            Snapshot.sendApplyNotifications()
                            repeat(RecompositionSteps) { yield() }
                            states.value
                        }
                    }
                } finally {
                    viewModelScope.coroutineContext.job.children.forEach { it.cancelAndJoin() }
                    scope.coroutineContext.job.cancelAndJoin()
                }
            }
        } finally {
            Dispatchers.resetMain()
            ui.close()
        }
    }
    thread(isDaemon = true) { run.run() }
    try {
        run.get(AsyncTestTimeoutSeconds, TimeUnit.SECONDS)
    } catch (e: ExecutionException) {
        throw e.cause ?: e
    }
}

private const val RecompositionSteps = 10
private const val AsyncTestTimeoutSeconds = 45L
