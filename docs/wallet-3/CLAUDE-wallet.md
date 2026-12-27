<!-- Tempel isi di bawah ini ke CLAUDE.md di akar repo wallet. -->
## UI Wallet 3.0
Paket spec ada di `docs/wallet-3/`. Sebelum menulis atau mengubah UI:
1. Baca `docs/wallet-3/PEDOMAN.md` (wajib, semua pekerja). Lalu `START.md` untuk tahu berkas mana yang perlu; jangan memuat seluruh paket.
2. Urutan kebenaran: kata terakhir Bahar, spec, gambar. Yang tidak ada di sana: berhenti, tulis di `docs/wallet-3/TANYA.md`. Jangan mengarang.
3. Hanya `Kit.colors`, `Kit.type`, `KitSize`, `KitRadius`, `KitCurve`, `KitTime`, dan komponen `com.ivy.ui.kit`. Tanpa komponen dan tema Material di layar.
4. Selesai (layar aplikasi; widget dan PDF: bagian "Uji" di spec-nya) = `bash docs/wallet-3/alat/cek-kit.sh <folder>` 0 temuan + `docs/wallet-3/alat/banding.py` LOLOS terang, gelap, dan 360 dp huruf 1,3 + gambarnya sudah dilihat.
5. Jangan mengubah spec, gambar, atau toleransi supaya lolos.
6. Commit atas nama bahawww <130915995+bahawww@users.noreply.github.com> saja, tanpa baris atribusi alat apa pun.
