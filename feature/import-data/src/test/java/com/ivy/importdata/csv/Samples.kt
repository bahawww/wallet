package com.ivy.importdata.csv

/** The two files of the pictures of layar/import.md. */
internal object Samples {
    const val AppHeader = "Waktu,Keterangan,Nominal,Jenis,Dompet,Ke dompet,Grup,Memo"
    private val firstOfApp = listOf(
        "24/12/2026,Warung Bu Sri,28.000,Pengeluaran,GoPay,,Makan,",
        "24/12/2026,Gojek,17.500,Pengeluaran,GoPay,,Transport,",
        "23/12/2026,Indomaret,86.400,Pengeluaran,BCA,,Belanja,",
        "23/12/2026,Simpan ke Dana darurat,1.750.000,Transfer,BCA,Dana darurat,,",
        "23/12/2026,Gaji Desember,10.000.000,Pemasukan,BCA,,Gaji,",
    )

    /** 50 rows. */
    val app: String = (listOf(AppHeader) + List(10) { firstOfApp }.flatten()).joinToString("\n")

    private const val BankHeader = "Tgl,Uraian,Cabang,D/K,Mutasi,Saldo,Rekening"
    private val firstOfBank = listOf(
        "12/23/26,SIMPAN KE DANA DARURAT,0412,D,1.750.000,8.465.500,7310",
        "12/23/26,GAJI DESEMBER,0412,K,10.000.000,10.215.500,7310",
        "12/22/26,CGV,0412,D,100.000,215.500,7310",
        "12/21/26,ISI SALDO GOPAY,0412,D,500.000,315.500,7310",
        "12/20/26,SUPERINDO,0412,D,243.000,815.500,7310",
    )

    /** 20 rows, one of them coming in. */
    val bank: String = (listOf(BankHeader) + firstOfBank + List(15) { firstOfBank[2] }).joinToString("\n")
}
