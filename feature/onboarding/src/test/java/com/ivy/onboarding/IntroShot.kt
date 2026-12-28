package com.ivy.onboarding

import androidx.compose.ui.graphics.toArgb
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.ui.kit.kitCardColor
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitShot
import com.ivy.wallet.domain.deprecated.logic.IntroSuggestion
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(TestParameterInjector::class)
class IntroShot : KitShot() {
    private val names = mapOf(
        IntroKind.Cash to "Tunai",
        IntroKind.Bca to "BCA",
        IntroKind.GoPay to "GoPay",
        IntroKind.Emergency to "Dana darurat",
    )
    private val categoryNames = listOf(
        "Makan", "Belanja", "Tagihan", "Transport", "Hiburan", "Gaji",
        "Sembako", "Kado", "Kesehatan", "Investasi", "Pinjaman", "Mobil",
        "Kerja", "Rumah", "Restoran", "Keluarga", "Sosial", "Pesan makan",
        "Liburan", "Gym", "Kursus", "Pakaian", "Kecantikan", "Pendidikan",
        "Hewan", "Olahraga",
    )
    private val balances = mapOf(
        IntroKind.Bca to 8_465_500.0,
        IntroKind.Cash to 700_000.0,
        IntroKind.GoPay to 1_284_500.0,
    )

    private fun account(kind: IntroKind, picked: Set<IntroKind>, filled: Boolean): IntroAccount {
        val name = names.getValue(kind)
        val color = if (kind == IntroKind.Emergency) 0xFFDCDDE2.toInt() else kitCardColor(name, 0).card.toArgb()
        return IntroAccount(
            key = kind.name,
            id = UUID(0, kind.ordinal + 1L),
            name = name,
            color = color,
            icon = kind.icon,
            currency = "IDR",
            orderNum = kind.ordinal.toDouble(),
            kind = kind,
            isPicked = kind in picked,
            isNew = true,
            isUsed = false,
            isInTotal = true,
            balance = balances[kind].takeIf { filled && kind in picked } ?: 0.0,
            typed = null,
            rate = 1.0,
        )
    }

    private fun state(
        step: OnboardingState,
        picked: Set<IntroKind> = setOf(IntroKind.Bca, IntroKind.Cash, IntroKind.GoPay),
        filled: Boolean = true,
        isViewOnly: Boolean = false,
    ): IntroState = IntroState(
        step = step,
        isViewOnly = isViewOnly,
        accounts = if (step == OnboardingState.First) {
            persistentListOf()
        } else {
            IntroKind.entries.map { account(it, picked, filled) }.toImmutableList()
        },
        categories = IntroSuggestion.entries.mapIndexed { index, suggestion ->
            IntroCategory(
                key = suggestion.name,
                id = UUID(1, index.toLong()),
                name = categoryNames[index],
                icon = suggestion.icon,
                type = suggestion.type,
                suggestion = suggestion,
                isPicked = index < IntroSuggestion.Chosen,
                isNew = true,
                isChanged = false,
                isUsed = false,
            )
        }.toImmutableList(),
        currency = "IDR",
        failures = 0,
    )

    private fun intro(picture: String, frame: KitFrame, state: IntroState, open: IntroSheet? = null): Unit =
        shot(picture, frame) { IntroPage(state, onEvent = {}, open = open) }

    @Test
    fun first(@TestParameter("L", "D", "K") frame: KitFrame): Unit =
        intro("intro", frame, state(OnboardingState.First))

    @Test
    fun accounts(@TestParameter("L", "D", "K") frame: KitFrame): Unit =
        intro("intro-akun", frame, state(OnboardingState.Accounts))

    @Test
    fun oneAccount(): Unit = intro(
        "intro-akun-awal",
        KitFrame.L,
        state(OnboardingState.Accounts, picked = setOf(IntroKind.Cash), filled = false),
    )

    @Test
    fun categories(@TestParameter("L", "D") frame: KitFrame): Unit =
        intro("intro-kategori", frame, state(OnboardingState.Categories))

    @Test
    fun categoriesNarrow(): Unit = intro(
        "intro-kategori",
        KitFrame.K,
        state(OnboardingState.Categories, picked = setOf(IntroKind.Cash), filled = false),
    )

    @Test
    fun newCategory(): Unit = intro(
        "intro-kategori-baru",
        KitFrame.L,
        state(OnboardingState.Categories, picked = setOf(IntroKind.Cash), filled = false),
        IntroSheet.EditCategory(null),
    )
}
