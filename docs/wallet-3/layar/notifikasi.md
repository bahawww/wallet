# Notifikasi (S.notif)
Gambar: notif-l, notif-d, notif-k (kecil), notif-izin-l, notif-blokir-d, notif-jam-l. Rupa notifikasinya sendiri: notifikasi-sistem.md.
2.0: sakelar `show_notifications` di `SettingsScreen.kt` DIGANTI halaman ini | `TransactionReminderLogic`, `IvyNotificationChannel` DIPAKAI | Screen BARU `NotificationsScreen`, polos

## Susunan
KitBar "Notifikasi". Baris tinggi min 56 mulai 8 di bawah awal isi, tanpa ubin, tanpa judul kelompok:
| Baris | Jenis | Kerja |
|---|---|---|
| Catat harian | SwitchRow | Hari itu belum ada transaksi: ingatkan di jam pilihan |
| Jam | KitRow, nilai "20.00" on2 | Mati kalau Catat harian tampil mati: `isDimmed` (03), tidak bisa diketuk |
| Tagihan | SwitchRow | Jam 09.00, jatuh tempo besok dan hari ini |
| Budget hampir habis | SwitchRow | 80 persen dan lewat batas |
| Backup gagal | SwitchRow | Auto backup gagal, sekali saja sampai berhasil lagi |

## Keadaan
| Keadaan | Rupa |
|---|---|
| Izin HP belum ada atau dicabut | SEMUA sakelar tampil mati, pilihan tersimpan tidak dihapus; izin diberi = pilihan lama menyala lagi. Cek ulang tiap `ON_RESUME` |
| Android < 13 | Tanpa popup izin; yang dicek `areNotificationsEnabled()` |
| Satu saluran dimatikan di HP | Sakelarnya tampil mati. Ketuk = simpan nyala dan buka `ACTION_CHANNEL_NOTIFICATION_SETTINGS` saluran itu; tampil nyala begitu salurannya nyala. Saluran yang belum pernah dibuat = dianggap nyala |
| Memuat, kosong, galat, offline, Hide saldo | Tidak ada bedanya |
| Setting, baris Notifikasi | "Nyala" kalau izin ada dan minimal satu menyala, selain itu "Mati" |

## Sentuhan
| Apa | Akibat |
|---|---|
| Sakelar mati, izin ada | Menyala langsung |
| Sakelar mati, izin belum ada | ConfirmPopup izin. Sakelar belum bergerak |
| Sakelar menyala | Mati langsung, tanpa tanya |
| Jam | TimeSheet "Jam" |

## Popup izin
Satu untuk semua layar, sudah ada (tahap 2, `legacy-code/.../ui/kit/`): `rememberNotificationAsk(): (jenis, onGranted) -> Unit`, dan `notificationsAllowed(context, jenis?)`. Isinya:
ConfirmPopup, ubin `kit_bell`, kiri "Nanti".
| | Judul | Kanan |
|---|---|---|
| Dialog Android masih bisa muncul | "Izinkan notifikasi?" | "Izinkan" = dialog Android |
| Sudah ditolak permanen, atau Android < 13 dimatikan | "Notifikasi diblokir HP" | "Buka setelan" = `ACTION_APP_NOTIFICATION_SETTINGS` |
Alasan, menurut sakelar yang diketuk: Catat harian "Buat ngingetin catat tiap hari.", Tagihan "Biar tagihan nggak telat.", Budget "Biar tahu sebelum budget habis.", Backup "Biar tahu kalau backup gagal."
- Diizinkan, juga lewat setelan HP (dicek di `ON_RESUME` berikutnya): `onGranted`, sakelar yang diketuk menyala. Ditolak: tetap mati, tanpa toast.
- `notif_asked` = true hanya saat dialog Android dibuka. "Permanen" = `notif_asked`, izin tidak ada, dan `shouldShowRequestPermissionRationale` false.
- Dipakai juga langganan-baru.md, alasan Tagihan.

## Data
Pekerja layar ini: `NotificationsViewModel` membaca dan menulis kunci `notif_daily`, `notif_bills`, `notif_budget`, `notif_backup` (Boolean), `notif_daily_minute` (Int, 1200 = 20.00); tiap ubahan menulis `show_notifications` = salah satu menyala, lalu `TransactionReminderLogic.scheduleReminder()`.
**Sudah ada** (tahap 1, pekerja Pengingat; bukan milik layar ini):
- `requestNotificationPermission()` di `RootActivity` dihapus: tidak ada izin yang diminta saat aplikasi dibuka.
- Tiap worker memeriksa kuncinya sendiri. `BudgetAlerts` tetap mencatat yang sudah tercapai walau mati (2.0).
- `TransactionReminderLogic`: ganti `REMINDER_HOUR` dengan menit pilihan. Selalu dijadwalkan dengan UPDATE + `setNextScheduleTimeOverride`, juga saat aplikasi dibuka; di akhir tiap jalan jadwalkan lagi ke jam itu besok (cara yang sama dengan pengingat tagihan 2.0), supaya tidak bergeser. `scheduleReminder()` menjadwalkan yang menyala dan `cancelUniqueWork` yang mati; dipanggil saat aplikasi dibuka dan tiap sakelar atau jam berubah. Tagihan tetap KEEP, 09.00. `testNow()` dihapus.

## Beres kalau
1. Naik dari 2.0 dengan notifikasi nyala dan izin ada: keempat sakelar menyala, jam 20.00.
2. Tolak dua kali di Android 13+: berikutnya judulnya "Notifikasi diblokir HP".
3. Jam diganti 21.30 pukul 20.10: pengingat datang hari itu juga 21.30, besok tetap 21.30.
4. Cabut izin di setelan HP, balik: semua sakelar mati; beri lagi: pilihan lama kembali.
