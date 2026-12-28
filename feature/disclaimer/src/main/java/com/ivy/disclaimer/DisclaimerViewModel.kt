package com.ivy.disclaimer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.ivy.data.repository.LegalRepository
import com.ivy.navigation.AfterAgree
import com.ivy.navigation.ImportScreen
import com.ivy.navigation.MainScreen
import com.ivy.navigation.Navigation
import com.ivy.navigation.OnboardingScreen
import com.ivy.ui.ComposeViewModel
import com.ivy.wallet.domain.deprecated.logic.PreloadDataLogic
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import timber.log.Timber

@HiltViewModel
class DisclaimerViewModel @Inject constructor(
    private val navigation: Navigation,
    private val legalRepo: LegalRepository,
    private val preloadDataLogic: PreloadDataLogic,
) : ComposeViewModel<DisclaimerViewState, DisclaimerViewEvent>() {

    private var failures by mutableIntStateOf(0)
    private var isBusy = false

    @Composable
    override fun uiState(): DisclaimerViewState {
        return DisclaimerViewState(
            checkboxes = LegalCheckboxes,
            failures = failures,
        )
    }

    override fun onEvent(event: DisclaimerViewEvent) {
        when (event) {
            is DisclaimerViewEvent.OnAgreeClick -> agree(event.next)
        }
    }

    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private fun agree(next: AfterAgree) {
        if (isBusy) return
        isBusy = true
        viewModelScope.launch {
            try {
                // "Lihat intro" only shows the text: nothing is written
                if (next != AfterAgree.ViewOnly) legalRepo.setDisclaimerAccepted(accepted = true)
                leave(next)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "The agreement could not be saved")
                failures++
            } finally {
                isBusy = false
            }
        }
    }

    private suspend fun leave(next: AfterAgree) {
        when (next) {
            AfterAgree.Existing -> navigation.back()
            AfterAgree.Start -> {
                preloadDataLogic.startEmpty()
                navigation.resetBackStack()
                navigation.navigateTo(MainScreen)
            }

            AfterAgree.Import, AfterAgree.Restore -> {
                preloadDataLogic.ensureSettings()
                navigation.back()
                navigation.navigateTo(
                    ImportScreen(launchedFromOnboarding = true, restoreBackup = next == AfterAgree.Restore)
                )
            }

            AfterAgree.ViewOnly -> {
                navigation.forget { it is OnboardingScreen }
                navigation.back()
            }
        }
    }

    companion object {
        // LEGAL text - do NOT extract or translate
        val LegalCheckboxes = listOf(
            CheckboxViewState(
                text = "I recognize this app is open-source and provided 'as-is' " + // kit-ok: teks hukum
                        "with no warranties, explicit or implied. " +
                        "I fully accept all risks of errors, defects, or failures, " +
                        "using the app solely at my own risk.",
                keyPhrase = "provided 'as-is' with no warranties",
            ),
            CheckboxViewState(
                text = "I understand there is no warranty for the accuracy, " + // kit-ok: teks hukum
                        "reliability, or completeness of my data. " +
                        "Manual data backup is my responsibility, and I agree to not hold " +
                        "the app liable for any data loss.",
                keyPhrase = "Manual data backup is my responsibility",
            ),
            CheckboxViewState(
                text = "I hereby release the app developers, contributors, " + // kit-ok: teks hukum
                        "and distributing company from any liability for " +
                        "claims, damages, legal fees, or losses, including those resulting " +
                        "from security breaches or data inaccuracies.",
                keyPhrase = "release the app developers, contributors, and distributing company " +
                        "from any liability",
            ),
            CheckboxViewState(
                text = "I am aware and accept that the app may display misleading information " + // kit-ok: teks hukum
                        "or contain inaccuracies. " +
                        "I assume full responsibility for verifying the integrity " +
                        "of financial data and calculations before making " +
                        "any decisions based on app data.",
                keyPhrase = "full responsibility for verifying the integrity of financial data",
            ),
        ).toImmutableList()
    }
}