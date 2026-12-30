# Moodling: spesifikasi

Aplikasi Android lokal. Kalender titik setahun: satu titik = satu hari, warnanya = mood hari itu, dan setiap mood bisa diberi deskripsi.

## Aturan kerja
- Kerjakan **hanya fase yang diminta**, lalu berhenti dan laporkan hasilnya. Mandor akan meninjau sebelum fase berikutnya.
- Jangan menambah fitur atau dependency di luar dokumen ini. Kalau terasa perlu, tanyakan dulu.
- Jangan commit atau push. Mandor yang mengurus git.
- Laporkan perintah yang dijalankan beserta hasil sebenarnya, termasuk yang gagal.

## Teknologi
- Kotlin, Jetpack Compose (Material 3), Room (SQLite). Satu modul `app`.
- Package dan applicationId: `com.moodling.app`. Nama aplikasi: `Moodling`.
- `compileSdk` 34, `targetSdk` 34, `minSdk` 26. JDK 21 untuk menjalankan Gradle.
- Pilih versi AGP, Kotlin, Compose BOM, dan Room yang stabil serta kompatibel dengan compileSdk 34.
- Lokasi SDK dibaca dari `local.properties` (tidak ikut git). Platform android-34 dan build-tools 34.0.0 sudah terpasang.
- Gradle Kotlin DSL, version catalog, dan Gradle wrapper ikut disimpan di proyek.
- Alur: UI -> ViewModel -> DAO -> SQLite. Tanpa framework DI dan tanpa multi-modul.

## Privasi
- Tanpa izin `INTERNET`, login, analytics, atau iklan.
- `android:allowBackup="false"`, dan data dikecualikan dari cloud backup maupun device transfer (`dataExtractionRules`).

## Data
Tabel `entries`:

| Kolom | Tipe | Keterangan |
|---|---|---|
| `date` | TEXT, primary key | Tanggal lokal ISO `yyyy-MM-dd` |
| `mood` | INTEGER | Wajib, 1 sampai 6 |
| `description` | TEXT | Deskripsi mood, boleh kosong |
| `updatedAt` | INTEGER | Epoch milidetik |

- Satu hari = satu mood + satu deskripsi. Menyimpan lagi di tanggal sama memperbarui entri itu.
- Mood di luar 1..6 dan tanggal setelah hari ini ditolak sebelum masuk database.

## Skala mood

| Skala | Label | Warna |
|---|---|---|
| 1 | Sangat buruk | `#8B1E1E` |
| 2 | Buruk | `#D9572B` |
| 3 | Kurang | `#E9A23B` |
| 4 | Lumayan | `#A9C46C` |
| 5 | Baik | `#3F9C8F` |
| 6 | Sangat baik | `#2F6FB5` |

Hanya satu palet. Angka dan label selalu tampil di panel, jadi mood tidak dibedakan lewat warna saja.

## Tema
Mengikuti tema terang/gelap HP sejak awal lewat `isSystemInDarkTheme()`, termasuk latar jendela saat aplikasi dibuka. Enam warna mood sama di kedua tema.

## Arahan desain
Karakter: jujur, tenang, pribadi, seperti buku harian yang diisi satu titik sehari. Arahan ini disusun dengan prinsip unslop oleh @heydamir (CC BY 4.0).

- **Warna hanya milik mood.** Latar, teks, tombol, dan navigasi netral. Jangan pakai skema ungu bawaan Material atau dynamic color. Tanpa gradien, glow, bayangan, emoji, atau kartu pembungkus kalender.

| Peran | Terang | Gelap |
|---|---|---|
| Latar | `#F7F7F5` | `#141415` |
| Teks utama | `#1E1E1C` | `#EDEDEB` |
| Teks sekunder | `#62625D` | `#A3A39E` |
| Titik kosong | `#DEDEDA` | `#2E2E30` |

- **Ciri khas:** titik yang punya deskripsi berlubang kecil di tengah, seperti manik-manik, dengan warna latar. Tanda yang sama dipakai di Cerita Mood. Jangan ada hiasan lain.
- **Titik:** lingkaran penuh berukuran sama. Hari depan hanya garis tepi tipis. Hari ini diberi ring warna teks utama dengan celah. Di tema gelap, titik mood 1 diberi garis tepi tipis terang supaya merah pekatnya tetap terlihat.
- **Huruf:** angka tahun memakai `FontFamily.Serif` 32sp; sisanya font sistem, 12sp ke atas, berat 400/500, angka tabular. Tanpa huruf kapital semua.
- **Tata letak:** kelipatan 4dp, margin tepi 16dp. Kepala halaman: tahun di kiri, panah tahun sebelum/sesudah di kanan (area sentuh 48dp). Lalu label bulan, kisi, dan legenda. Label tanggal cukup 1, 5, 10, 15, 20, 25, 30. Tinggi baris mengisi layar dengan minimum 20dp; kalau layar pendek, kisi bisa digulir.
- **Legenda:** enam titik dengan angka 1 sampai 6, dengan "Sangat buruk" di ujung kiri dan "Sangat baik" di ujung kanan.
- **Teks antarmuka:** pendek, tanpa tanda seru, tanpa sapaan.
- **Gerak:** hanya transisi warna singkat saat titik berubah. Tanpa animasi berulang.

## Layar (semua teks berbahasa Indonesia, di `strings.xml`)
1. **Kalender (utama):** 12 kolom bulan x 31 baris tanggal, setahun terlihat sekaligus. Hari kosong abu-abu, tanggal yang tidak ada dibiarkan kosong, hari ini diberi ring, hari depan redup dan terkunci. Titik yang punya deskripsi diberi tanda kecil. Tahun bisa diganti.
2. **Panel isi hari (bottom sheet):** tanggal lengkap, 6 pilihan mood, kolom multi-baris "Apa yang bikin kamu merasa begini?", simpan, hapus dengan konfirmasi, serta panah ke hari sebelum/sesudahnya. Mood wajib, deskripsi opsional tanpa batas panjang. Teks yang belum disimpan tidak boleh hilang diam-diam saat pindah hari, panel ditutup, atau layar diputar.
3. **Cerita Mood:** daftar entri yang punya deskripsi, terbaru di atas, dengan warna mood, tanggal, dan isi. Ketuk untuk membuka panel yang sama.

## Fase

### Fase 1: setup proyek
Kerangka proyek sesuai bagian Teknologi dan Privasi, `.gitignore` Android, dan satu Activity Compose yang menampilkan teks "Moodling". Belum ada database atau fitur; Room ditambahkan di fase 2.

Lolos jika:
- `.\gradlew.bat assembleDebug` dan `.\gradlew.bat lintDebug` berhasil.
- APK ada di `app/build/outputs/apk/debug/`.
- Manifest hasil merge tidak memuat izin `INTERNET`.

### Fase 2: database dan validasi
Entity, DAO, database, dan validasi. Lolos jika tes simpan, edit, hapus, mood di luar 1..6, dan tanggal depan semuanya berhasil.

### Fase 3: kalender
Layar Kalender dari data database. Lolos jika tes tahun kabisat, tanggal yang tidak ada, dan penanda hari ini berhasil.

### Fase 4: panel mood dan deskripsi
Panel lengkap. Lolos jika data tetap ada setelah aplikasi ditutup paksa dan teks yang belum disimpan terlindungi.

### Fase 5: penyelesaian
Cerita Mood, ikon aplikasi (adaptive icon), pemeriksaan akhir dark mode di semua layar, label TalkBack, export/import JSON lewat pemilih file sistem (import divalidasi seluruhnya sebelum menulis, dan meminta konfirmasi sebelum menimpa), serta README. Lolos jika alur lengkap berjalan di emulator atau HP.

## Di luar cakupan
Notifikasi pengingat, grafik statistik, foto, widget, kunci PIN, ganti tema palet, dan beberapa catatan per hari.
