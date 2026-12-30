# Moodling

Aplikasi Android lokal untuk mencatat mood harian dalam bentuk kalender titik setahun. Satu titik mewakili satu hari, warnanya menunjukkan skala mood 1 sampai 6, dan setiap hari dapat diberi deskripsi singkat maupun panjang.

## Tangkapan layar

<img src="docs/kalender.png" alt="Kalender tahunan" width="200">
<img src="docs/bulan.png" alt="Tampilan bulan" width="200">
<img src="docs/goal.png" alt="Kalender goal" width="200">
<img src="docs/cerita.png" alt="Cerita mood" width="200">

## Fitur utama

- **Kalender tahunan dan bulanan:** tampilan tahun berisi 12 blok bulan (3 kolom x 4 baris) dengan kolom mulai Minggu. Ketuk satu blok bulan untuk membuka tampilan bulan dengan titik bernomor tanggal, penanda hari ini, dan navigasi lintas tahun.
- **Panel isi hari:** ketuk hari ini atau hari lampau untuk memilih mood (1 Sangat buruk sampai 6 Sangat baik), menulis deskripsi tanpa batas panjang, berpindah hari, atau menghapus dengan konfirmasi. Draf yang belum disimpan dilindungi dialog konfirmasi dan bertahan saat layar diputar atau proses dimatikan sistem.
- **Kalender goal:** buat goal dengan nama, tanggal mulai, dan tanggal target. Titik goal membaca data mood yang sama dengan kalender utama, sehingga perubahan di satu tempat langsung tampil di tempat lain. Menghapus goal tidak menghapus data mood.
- **Cerita mood:** daftar entri yang memiliki deskripsi, terbaru di atas, dikelompokkan per bulan. Ketuk entri untuk membuka panel hari yang sama.
- **Cadangan lokal JSON:** ekspor dan impor seluruh mood serta goal lewat pemilih berkas sistem. Impor memvalidasi seluruh isi berkas sebelum menulis ke database, menampilkan jumlah entri baru, entri yang akan ditimpa, dan goal baru, serta mempertahankan entri yang tidak ada di berkas.
- **Tema terang dan gelap:** mengikuti pengaturan sistem sejak awal dibuka, termasuk latar jendela, dengan enam warna mood yang konsisten dan garis tepi tipis pada warna yang kontrasnya di bawah 3:1 terhadap latar.

## Arsitektur singkat

- Satu modul Android (`app`) dengan Kotlin, Jetpack Compose (Material 3), dan Room (SQLite).
- Alur data: `UI -> ViewModel -> Repository -> DAO -> SQLite`, tanpa framework DI.
- Paket utama:
  - `com.moodling.app.data`: entity `MoodEntry`, `MoodEntryDao`, `MoodEntryValidator`, `MoodRepository`, dan `MoodlingDatabase` (versi 2 dengan migrasi `1 -> 2` dan skema diekspor ke `app/schemas/`).
  - `com.moodling.app.calendar`: logika murni kalender (`MonthCalendarGrid`), `CalendarViewModel`, `CalendarScreen`, dan `DayEditorSheet`.
  - `com.moodling.app.goal`: `GoalEntity`, `GoalDao`, `GoalValidator`, `GoalProgress`, `GoalDateConverter`, `GoalViewModel`, layar daftar/detail, dan form goal.
  - `com.moodling.app.story`: pengelompokan cerita per bulan dan `StoryScreen`.
  - `com.moodling.app.backup`: `BackupCodec` (`org.json` bawaan Android), `BackupRepository` (transaksi Room), `BackupViewModel`, dan `BackupSheet`.
  - `com.moodling.app.ui.theme`: palet netral, enam warna mood, perhitungan kontras teks, dan garis tepi kontras tanda mood.

## Privasi

- Tanpa izin `INTERNET`, tanpa akun atau login, tanpa analytics, dan tanpa iklan.
- Seluruh data disimpan hanya di penyimpanan lokal aplikasi.
- `android:allowBackup="false"` dan `dataExtractionRules` mengecualikan data dari cloud backup maupun device transfer.
- Berkas JSON hasil ekspor bersifat tidak terenkripsi dan dapat dibaca oleh siapa pun yang memegang berkas tersebut.

## Cara build dan menjalankan tes

Prasyarat: JDK 21 dan Android SDK dengan platform `android-34` serta `build-tools 34.0.0`. Lokasi SDK diatur melalui `local.properties` (tidak ikut git).

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug lintDebug
```

- APK debug dibuat di `app/build/outputs/apk/debug/app-debug.apk`.
- Laporan lint dibuat di `app/build/reports/lint-results-debug.html`.
- Tes unit JVM memakai Robolectric (SDK 34), database Room in-memory, serta tes migrasi SQLite versi 1 ke 2.

## Batasan saat ini

- Tidak ada pengingat atau notifikasi harian.
- Tidak ada grafik statistik, foto, widget layar utama, kunci PIN, atau pilihan palet warna lain.
- Satu hari hanya menyimpan satu mood dan satu deskripsi.
- Teks draf yang lebih dari 50.000 karakter tidak disimpan langsung ke `SavedStateHandle` untuk menghindari batas transaksi Android; saat proses dipulihkan, teks dimuat ulang dari database.
- Rentang goal dibatasi maksimal 3.660 hari, dan ukuran berkas impor dibatasi maksimal 20 MB. Deskripsi di atas 500.000 karakter ditolak saat impor.
- Berkas ekspor JSON belum mendukung enkripsi kata sandi.
