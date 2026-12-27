# App lock (S.kunci, S.applock, S.terakhir)
Gambar: kunci-l/d/k, kunci-kosong-l, kunci-salah-l/d, kunci-tunggu-l/d, kunci-lupa-l, kunci-tanpa-fingerprint-l, kunci-buat-l, kunci-ulangi-l, kunci-beda-l, kunci-lama-l, applock-l/d/k, applock-mati-l, applock-lama-l, terakhir-l/d (contoh layar HP, tidak dibandingkan) | BARU: baru/kunci-naik-l
2.0: app/ui/applocked/AppLockedScreen.kt DIGANTI | RootViewModel (appLocked, lockApp, unlockApp, hitungan jeda), RootActivity (FLAG_SECURE, urutan navigasi) DIPAKAI TERUS | `AppLockScreen(step)`: Settings, TurnOff, OldPin, NewPin
PIN sendiri 6 angka. Kunci HP hanya untuk Lupa PIN dan pengguna 2.0.

## Berkas
| Letak | Isi |
|---|---|
| `kit/pin` (shared/ui/core) | `PinPage(state, onEvent)`, `AppLockPage(state, onEvent)`: tanpa ViewModel, uji gambarnya di `shared/ui/testing/src/test/java/com/ivy/ui/testing/kit/pin/` (modul app tidak punya Paparazzi) |
| `app/.../ui/applocked` | `LockScreen.kt` (lapisan kunci, dibungkus `KitWindow` SENDIRI dengan `KitFloating(KitDock.None, null)` untuk popup Lupa PIN, karena milik WalletFrame ada di bawahnya), `AppLockScreen.kt`, ViewModel keduanya, `AppLock.kt` (@Singleton: simpan, cek, hapus PIN, hitungan salah dan tunggu; dipakai bersama semua mode) |

## PinPage, lima mode
| Mode | Judul | Bar | Berhasil |
|---|---|---|---|
| Buka | "PIN" (16sp w500 on2) | tanpa bar | layar di bawahnya |
| Matiin | "PIN" | Kembali | App lock mati, PIN dihapus, balik ke App lock |
| Lama (Ganti PIN) | "PIN lama" | Kembali | lanjut mode Buat |
| Buat | "Buat PIN" | Kembali | lanjut Ulangi |
| Ulangi | "Ulangi PIN" | Kembali | tersimpan, App lock nyala, balik. Dari Ganti atau Lupa: toast "PIN udah diganti" (di layar tujuan; dari layar kunci: RootActivity memanggilnya di dalam isi `WalletFrame`, dengan `LocalKitOverlay` di sana) |
Judul selain "PIN": 19sp w600 on. Beda di Ulangi: "PIN-nya beda", mulai lagi dari Buat.
- Dari halaman App lock ke Matiin, Lama, Buat = Push. Lama ke Buat ke Ulangi = DI TEMPAT (judul silang, titik kosong lagi), PIN pertama hanya di memori ViewModel.
- Kembali di mode selain Buka = keluar ke halaman App lock tanpa perubahan. Sesudah Lupa PIN di layar kunci: balik ke mode Buka, PIN lama tetap berlaku.
- Fingerprint hanya di Buka dan Matiin. Lupa PIN di Buka, Matiin, Lama; dari dua yang terakhir selesainya ke App lock, tetap nyala.

## Susunan
Maks lebar 480 di tengah, sisi 20, isi mulai bar status + 56, bawah inset nav + 22.
1. Sisa ruang (weight 1), isinya di tengah: `WalletIconBlack` 132x104; 18; judul (kotak 36k); 18; enam titik 12, jarak 18 (kosong = garis 1,5 on4, terisi = on); 8; "Lupa PIN" (tinggi 44, 15sp w600 on2, menggantung: tidak ikut menghitung tengah).
2. Papan: tinggi 354, sisi 14 lagi, 3 kolom, 4 baris 84, jarak tegak 6. Tombol 84 bulat, angka 34kb w500 ls -.04em tnum. Kiri bawah `kit_finger` 36, kanan bawah `kit_bksp` 32. Tekan = sf seketika, hilang .35 s.
Jendela pendek: papan boleh mengecil sampai 210 (baris ikut); ruang atas < 270: dompet hilang; < 150: judul 28k, jarak titik 8. Tinggi < 600: isi mulai bar status + 4, papan sampai 176, jarak tegak 2, angka 28kb. Mendatar: tahap 6 (07).

## Keadaan
| Keadaan | Yang berubah |
|---|---|
| Kosong | hapus alfa 0 dan tidak bisa disentuh |
| Salah | "PIN salah", titik goyang lalu kosong, "Lupa PIN" muncul (tetap sampai berhasil) |
| Tunggu | tiap 5 kali salah berturut: 30, 60, 120, 240, 480 detik (paling lama 480). Judul "Tunggu 24 detik" menghitung turun, semua angka on3 dan mati. Fingerprint dan Lupa PIN tetap jalan |
| Mode Buat, Ulangi | tanpa Lupa PIN, tanpa tunggu |
| Belum ada PIN (naik dari 2.0, hasil restore) | kunci-naik-l: hanya dompet di tengah dan KitButton "Buka Wallet" (sisi 20, inset nav + 22). Kunci HP muncul sendiri 560 ms, tombol memunculkannya lagi |
| Fingerprint mati di setelan, HP tanpa sensor, atau belum ada jari terdaftar | tempat fingerprint kosong; papan tidak bergeser |
| Data belum terbaca | latar bg saja (2.0: `isLocked == null`) |
| App lock mati (applock) | empat baris di bawahnya mati: `isDimmed` (03), sakelar Fingerprint tampil off tanpa mengubah pilihannya |
Offline, Hide saldo, angka besar: tidak ada pengaruh.

## Halaman App lock
KitBar "App lock", polos. Dompet: atas 30, bawah 40. Lalu baris tinggi 56, tanpa panah: SwitchRow "App lock"; SwitchRow "Fingerprint" (disembunyikan kalau HP tanpa sensor; sensor ada tapi belum ada jari: ketuk = buka setelan keamanan HP); "Lock setelah" + nilai on2; "Ganti PIN"; "Lock sekarang".
Lembar "Lock setelah" (ListSheet): Langsung, 1 menit (bawaan), 5 menit.

## Sentuhan
| Apa | Akibat |
|---|---|
| Sakelar nyala | mode Buat (Push). Batal = tetap mati |
| Sakelar mati | mode Matiin, fingerprint boleh |
| Ganti PIN | mode Lama |
| Lock sekarang | terkunci seketika |
| Angka ke-6 | tunggu 260 ms (titik penuh terlihat), lalu diperiksa; ketukan lain diabaikan |
| Kembali di mode Buka | keluar ke Home, tidak pernah masuk |
| Lupa PIN | ConfirmPopup di bawah |

## Fingerprint dan Lupa PIN: UI milik Android
- BiometricPrompt, judul "Buka Wallet" (Matiin: "Matiin App lock"), tombol negatif "Pakai PIN", `BIOMETRIC_WEAK` saja, `setConfirmationRequired(false)`. Muncul sendiri 560 ms sesudah layar kunci tampil, sekali per kunci, hanya kalau belum ada angka. Jangan menggambar lembarnya sendiri.
- Gagal atau dibatalkan: tetap di PIN tanpa pesan. Berhasil menghapus hitungan salah.
- Lupa PIN: popup ikon `kit_lock`, "Lupa PIN?", "Buka pakai kunci HP, terus bikin PIN baru.", Batal / Lanjut. Lanjut: API 30+ BiometricPrompt dengan `DEVICE_CREDENTIAL` saja; API 28 dan 29 `KeyguardManager.createConfirmDeviceCredentialIntent`. Berhasil = mode Buat, lalu masuk.
- HP tanpa kunci layar: popup yang sama, kalimat "Pasang kunci layar HP dulu, terus coba lagi.", kanan "Buka setelan" (`ACTION_SECURITY_SETTINGS`).

## Kapan terkunci
- Aplikasi mulai dari mati; atau kembali sesudah lebih lama dari "Lock setelah" (jam 2.0: elapsedRealtime sejak onPause). Langsung = 0 detik.
- Pengecualian: yang dibuka Wallet sendiri (pemilih file, bagikan, browser, setelan HP, izin, BiometricPrompt) tidak dihitung keluar; pulang lebih dari 5 menit = terkunci. Caranya satu tanda `openedByWallet` di RootViewModel, dinyalakan oleh RootActivity: `startActivityForResult(intent, code, options)` ditimpa (semua `startActivity` dan ActivityResultLauncher lewat sini), `ActivityCompat.setPermissionCompatDelegate` (dua fungsinya mengembalikan false: dialog izin tetap dibuka Android), dan sebelum `BiometricPrompt.authenticate`. Dipadamkan di onResume. Modul lain tidak perlu diubah.
- Dari widget, notifikasi, ubin, shortcut: kunci dulu, lalu layar tujuannya (tumpukan sudah disiapkan seperti 2.0).
- Kunci = lapisan paling atas di RootActivity, bukan Screen. Isi di bawahnya tetap tersusun supaya draf aman, tetapi alfa 0, tanpa sentuhan, `clearAndSetSemantics {}`. Mulai dari mati: isi baru disusun sesudah terbuka.

## Aplikasi terakhir (S.terakhir)
App lock nyala dan `openedByWallet` padam: di ON_PAUSE gambar penutup satu bingkai tanpa animasi: bg + `WalletIconBlack` di tengah, skala 1,47; hilang di ON_RESUME. FLAG_SECURE saat kehilangan fokus tetap seperti 2.0. Jadi kartu hidup menampilkan dompet tertutup, dan gambar yang disimpan Android boleh kosong. Yang wajib: isi tidak pernah terlihat. Penutup tidak tampil saat hanya bayangan notifikasi yang ditarik (fokus hilang tanpa pause).

## Gerak
Titik terisi: skala .4 ke 1 .22 s ease, alfa .14 s. Judul silang .22 s. Lupa PIN alfa .22 s. Salah: x 0,-9,8,-5,3,0 dalam .38 s Out, haptik Reject. Terbuka: kunci alfa ke 0 .16 s Out, isi alfa .3 s tunda .08. Gerak mati: tanpa goyang, langsung.

## Aksesibilitas
Dompet dekoratif. Titik satu simpul, liveRegion Polite: "PIN, 0 dari 6 angka", "3 dari 6 angka", "PIN salah, 0 dari 6 angka"; angkanya tidak pernah dibacakan. Tunggu dibacakan sekali ("Tunggu 30 detik"), bukan tiap detik. Tombol "Pakai fingerprint", "Hapus angka".

## Data
Ada: `SharedPrefs.APP_LOCK_ENABLED`, `RootViewModel.USER_INACTIVITY_TIME_LIMIT` (jadi nilai setelan).
Tambah di SharedPrefs, bukan database: `app_lock_pin` ("garam:hash", PBKDF2WithHmacSHA256, garam 16 byte acak, 120.000 putaran, di Dispatchers.Default), `app_lock_biometric` (bawaan true), `app_lock_after_seconds` (0, 60, 300; bawaan 60), `app_lock_wrong_count`, `app_lock_wait_until` (elapsedRealtime) + `app_lock_boot` (`Settings.Global.BOOT_COUNT`). Boot berbeda: jeda diulang penuh. Tidak satu pun masuk ke backup; PIN tidak pernah masuk log.
- Pengguna 2.0 atau hasil restore dengan `lock_app = true` tanpa PIN: buka sekali lewat kunci HP (cara sama dengan Lupa PIN; HP tanpa kunci layar: langsung), lalu mode Buat di lapisan kunci. Kembali dari sana = App lock mati, masuk.
- Restore di HP yang sudah punya PIN: PIN HP ini tetap berlaku, sakelarnya ikut backup.

## Beres kalau
1. 5 kali salah, aplikasi ditutup paksa, dibuka lagi: hitungan tunggu tetap jalan.
2. PIN tidak ada di prefs, log, atau ZIP backup sebagai teks.
3. Kunci nyala: Recents tidak pernah menampilkan angka, terang dan gelap.
4. Export lewat pemilih file dengan "Langsung": kembali tanpa diminta PIN.
5. Update dari 2.0 dengan kunci nyala: diminta kunci HP, lalu "Buat PIN", data utuh.
6. 360x780 huruf 1,3: 12 tombol utuh, tidak menimpa "Lupa PIN" (346 sampai 390 dan papan mulai 386: 4 dp area sentuh boleh bertemu, teksnya tidak).
