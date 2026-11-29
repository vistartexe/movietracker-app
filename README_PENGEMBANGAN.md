# MovieTracker — pengembangan F1–F9

Buka folder MovieTracker di Android Studio, lakukan Gradle Sync, jalankan app. Struktur Java/XML/SQLite asli dipertahankan. Tidak perlu menghapus database lama.

- F1/F2: login, daftar, genre, detail, favorit, rating asli.
- F3: filter mood (genre) dan durasi (runtime) langsung ke API TMDB.
- F4 (Nobar Match): DIHAPUS karena terlalu kompleks (Firebase, room multipemain). Ketergantungan Firebase dan `google-services.json` ikut dihapus.
- F5: AI Rekomendasi berbasis kata kunci (komedi, romantis, horor, sci-fi, aksi) yang mengambil film asli dari TMDB; kuota harian tersimpan lokal. Belum memakai model bahasa/Groq.
- F6: tautan platform resmi; tidak memverifikasi ketersediaan judul/wilayah.
- F7: tautan situs penjual tiket resmi; tidak menjual tiket atau memverifikasi jadwal.
- F8: simulasi Gratis 5 dan Plus 50 respons sukses per hari, tersimpan lokal per akun; belum ada pembayaran, iklan, atau validasi server.
- F9 (Riwayat Nobar): DIHAPUS bersama Nobar.

## Uji manual
1. Login atau daftar, buka halaman utama, pastikan fitur lama berjalan.
2. Filter komedi dan 101–120 menit; buka detail hasil.
3. Pilih genre: daftar film (poster, skor, sinopsis) harus muncul dari TMDB; tekan "Muat lebih banyak"; matikan internet dan buka lagi untuk melihat data tersimpan.
4. Buka AI Rekomendasi, ketik "film komedi" atau pilih chip; hasilnya film asli dari TMDB. Periksa kuota harian (Gratis 5, Plus 50).
5. Buka detail film, coba tautan platform dan tiket.
6. Ubah paket demo dan cek batas AI.

Validasi XML dilakukan. Build APK dan pengujian perangkat/API belum dilakukan karena Android SDK dan kredensial tidak tersedia di lingkungan pengerjaan.

## Patch login/home
Pemulihan sesi pada MainActivity, pembersihan task saat login, pencegahan pengalihan berulang pada sesi tidak valid, dan pemuatan ikon home dengan AppCompat serta ripple eksplisit. XML dan ID diperiksa statis. Build dan pengujian perangkat belum dilakukan; jika crash berlanjut, periksa FATAL EXCEPTION pada Logcat.

## Data film dari TMDB (WAJIB diisi API key)
Daftar film kini diambil dari The Movie Database (https://www.themoviedb.org), bukan data contoh lagi: poster, judul, tahun, sinopsis Bahasa Indonesia, skor, dan durasi.

1. Daftar akun gratis di themoviedb.org, lalu buka Settings > API dan buat **API Key (v3 auth)**.
2. Buka `local.properties` di root proyek, isi baris `TMDB_API_KEY=` dengan key tersebut (file ini tidak ikut ke Git).
3. Gradle Sync lalu jalankan. Tanpa key, aplikasi menampilkan pesan "API key TMDB belum diisi" dan hanya menampilkan data yang sudah tersimpan.

Cara kerja: film dari API disimpan ke SQLite (cache) dengan ID yang sama dengan ID TMDB, sehingga favorit dan rating tetap berfungsi dan data tetap bisa dilihat saat offline. Database versi lama otomatis dimigrasi: film contoh dan favorit/rating lamanya dibuang, akun pengguna tetap ada. Poster dimuat dengan Glide.

Atribusi (wajib oleh TMDB): "Produk ini menggunakan TMDB API tetapi tidak didukung atau disertifikasi oleh TMDB." (sudah ada di halaman utama).
