@file:Suppress("MagicNumber", "DataClassDefaultValues")

package com.ivy.ui.testing.kit

import java.time.LocalDate

/**
 * One envelope of a picture. [limit] is without what is [carried] from the last period. [seed] tilts the notes.
 * [categories] empty = Semua pengeluaran. The days and rows of its page: `KitFixture`, the same categories.
 */
data class FxEnvelope(
    val name: String,
    val categories: List<String>,
    val limit: Long,
    val spent: Long,
    val seed: Int,
    val perDay: Long,
    val carried: Long = 0,
    val isWeekly: Boolean = false,
) {
    val left: Long get() = limit + carried - spent
}

/** One jar of a picture. Its slot is its place in the list, from 1. */
data class FxJar(val name: String, val account: String, val target: Long, val saved: Long, val deadline: LocalDate?)

/** An account that only some pictures have, on top of `KitFixture.Accounts`. */
data class FxExtraAccount(
    val name: String,
    val color: Long,
    val icon: String,
    val balance: Double,
    val currency: String = "IDR",
)

/** The budgets and goals behind the pictures that do not show the lists of [KitFixture]. */
object KitFixtureStates {
    /** beranda-panjang (total 135.906.789) */
    val LongName = FxExtraAccount("Rekening gaji kantor", 0xFF2457D6, "bank", 123_456_789.0)

    /** beranda-banyak: both; akun-porsi-lima: OVO and [CreditCard] */
    val Ovo = FxExtraAccount("OVO", 0xFF5726D7, "account", 300_000.0)
    val Jago = FxExtraAccount("Jago", 0xFFD97000, "bank", 250_000.0)

    /** akun-asing, akun-luar, satu-akun-usd, satu-langganan-usd, langganan-baru-usd; the first two also [CreditCard] */
    val Dollars = FxExtraAccount("Jenius USD", 0xFF6350E0, "bank", 1_200.5, "USD")
    val CreditCard = FxExtraAccount("Kartu kredit", 0xFF2B2B30, "kit_cat_credit_card", -850_000.0)

    /** akun-kembar */
    val SecondBca = FxExtraAccount("BCA 2", 0xFF0060AF, "bank", 3_000_000.0)

    private val Food = FxEnvelope("Makan", listOf("makan"), 1_500_000, 1_280_000, 114, 27_500)
    private val Shopping = FxEnvelope("Belanja", listOf("belanja"), 1_200_000, 945_000, 105, 31_800)
    private val Fun = FxEnvelope("Hiburan", listOf("hiburan"), 500_000, 573_000, 111, 0)

    /** budget-l, -d, -k, -hide, -urut; satu-budget-l, -over, -hide, -kategori, -hapus, -galat */
    val Budgets = listOf(
        Food,
        Shopping,
        FxEnvelope("Transport", listOf("transport"), 700_000, 612_000, 125, 11_000),
        Fun,
    )

    /** budget-minggu-saja */
    val WeeklyOnly = listOf(
        FxEnvelope("Makan siang", listOf("makan"), 250_000, 84_000, 110, 41_500, isWeekly = true),
        FxEnvelope("Transport", listOf("transport"), 100_000, 17_500, 118, 20_600, isWeekly = true),
    )

    /** budget-semua, -minggu, -hitungan; satu-budget-lalu, -hitungan, -periode (Makan), -banyak, -kategori-banyak (Belanja ...) */
    val AllAndWeekly = listOf(
        FxEnvelope("Semua pengeluaran", emptyList(), 5_000_000, 4_260_000, 116, 92_500),
        FxEnvelope("Makan", listOf("makan"), 1_500_000, 1_280_000, 110, 84_700, carried = 458_000),
        FxEnvelope(
            "Belanja dan jalan-jalan",
            listOf("belanja", "hiburan", "transport"),
            2_200_000,
            2_130_000,
            99,
            8_700,
        ),
    ) + WeeklyOnly

    /** budget-satu */
    val One = listOf(Food)

    /** budget-tiga */
    val Three = listOf(Food, Shopping, FxEnvelope("Hiburan", listOf("hiburan"), 573_000, 573_000, 105, 0))

    /** budget-over */
    val Over = listOf(FxEnvelope("Makan", listOf("makan"), 1_000_000, 1_280_000, 114, 0), Fun)

    /** baru/budget-besar-k; the second one: baru/satu-budget-besar-k */
    val Big = listOf(
        FxEnvelope("Semua pengeluaran keluarga", emptyList(), 123_456_789_000, 4_260_000, 116, 15_431_566_100),
        FxEnvelope("Makan bareng keluarga", listOf("makan"), 98_765_432_100, 1_280_000, 110, 12_345_519_000),
        FxEnvelope("Transportasi antarkota", listOf("transport"), 100_000, 612_000, 117, 0),
    )

    /** satu-budget-sepi */
    val Quiet = listOf(FxEnvelope("Umrah", listOf("gaji"), 3_000_000, 0, 104, 375_000))

    private val Laptop = FxJar("Laptop", "bca", 9_000_000, 600_000, LocalDate.of(2027, 12, 31))
    private val Bike = FxJar("Motor", "bca", 7_500_000, 7_500_000, LocalDate.of(2027, 5, 31))

    /** goals-satu */
    val OneGoal = listOf(Laptop)

    /** goals-dua */
    val TwoGoals = listOf(Laptop, Bike)

    /** goals-campur; satu-goal-penuh, -lewat, -tanpa-deadline and baru/satu-goal-besar-k: one of them each */
    val MixedGoals = listOf(
        Bike,
        FxJar("Kamera", "bca", 9_000_000, 600_000, LocalDate.of(2026, 10, 31)),
        FxJar("Nikah", "darurat", 80_000_000, 0, null),
        FxJar("Umroh sekeluarga tahun depan", "gopay", 123_456_789_000, 300_000, LocalDate.of(2028, 8, 31)),
    )

    /** goals-kurang; the first one alone: satu-goal-saldo-kurang */
    val ShortGoals = listOf(FxJar("Dana darurat", "darurat", 6_000_000, 2_500_000, LocalDate.of(2027, 8, 31)), Laptop)

    /** satu-goal-nabung-habis */
    val NothingFree = listOf(FxJar("Dana darurat", "darurat", 6_000_000, 2_000_000, LocalDate.of(2027, 8, 31)))

    /** satu-goal-lebih */
    val MoreThanEnough = listOf(Bike.copy(saved = 8_000_000))
}
