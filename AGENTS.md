# Wallet 3.0: aturan untuk semua agent

Aplikasi Android pencatat keuangan (Kotlin, Compose). UI 2.0 sedang diganti UI 3.0 di cabang `wallet-3`.
Baca berurutan, jangan memuat seluruh paket:

1. `docs/wallet-3/HANDOVER.md`: posisi terakhir, yang tersisa, cara mulai.
2. `CLAUDE.md`: enam aturan kerja. Berlaku untuk semua agent, bukan hanya Claude.
3. `docs/wallet-3/PEDOMAN.md`: aturan rupa dan gerbang tiap layar.
4. `docs/wallet-3/ATURAN-PEKERJA.md`: cara kerja sehari-hari dan alatnya.
5. `docs/wallet-3/START.md` dan `RENCANA.md`: spec mana untuk layar mana, dan urutan tahap.

## Yang paling sering dilanggar
- Yang terlihat ikut GAMBAR di `docs/wallet-3/gambar/`. Perilaku, data, gerak, dan TalkBack ikut spec. Gambar ada di repo privat `bahawww/wallet-3-desain` (cara pasang: HANDOVER).
- Tidak ada di gambar maupun spec: tulis di `docs/wallet-3/TANYA.md`, jangan mengarang.
- Hanya `Kit.*` dan komponen `com.ivy.ui.kit`. Tanpa Material di layar.
- Jangan mengubah spec, gambar, toleransi, atau uji supaya lolos.
- Data pengguna tidak pernah dihapus saat naik versi. Backup lama harus tetap terbaca.
- `main` tetap 2.0. Merge, tag, dan rilis hanya setelah Bahar bilang boleh.
- Commit: author dan committer `bahawww <130915995+bahawww@users.noreply.github.com>`, tanpa baris atribusi alat apa pun. Push hanya ke `wallet-3`.
- Repo ini publik. Jangan commit `gambar/`, `kode/`, `aset/`, `catatan/`, tautan paket desain, atau data pribadi.
