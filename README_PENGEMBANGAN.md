# MovieTracker — pengembangan F1–F9 + penyempurnaan UI

Buka folder MovieTracker di Android Studio, lakukan Gradle Sync, jalankan app. Struktur Java/XML/SQLite asli dipertahankan. Tidak perlu menghapus database lama.

Tampilan memakai tema oranye yang seragam, ikon aplikasi yang sama dengan logo login/beranda, carousel film yang sedang tayang di bioskop, halaman bioskop terdekat (daftar + peta ilustrasi lokal), halaman tiket resmi, penyedia streaming resmi di detail film, riwayat chatbot yang tersimpan, serta banner AdMob yang hanya tampil untuk pengguna paket Gratis.

- F1/F2: login, daftar, genre, detail, favorit, rating asli.
- F3: filter mood (genre) dan durasi (runtime) langsung ke API TMDB.
- F4 (Nobar Match): DIHAPUS karena terlalu kompleks (Firebase, room multipemain). Ketergantungan Firebase dan `google-services.json` ikut dihapus.
- F5: AI Rekomendasi berbasis kata kunci (komedi, romantis, horor, sci-fi, aksi) yang mengambil film asli dari TMDB dan menampilkan platform menonton resmi per film jika tersedia; kuota harian tersimpan lokal. Belum memakai model bahasa/Groq.
- F6: tautan platform resmi; tidak memverifikasi ketersediaan judul/wilayah.
- F7: tautan situs penjual tiket resmi; tidak menjual tiket atau memverifikasi jadwal.
- F8: simulasi Gratis 5 dan Plus 50 respons sukses per hari, tersimpan lokal per akun; belum ada pembayaran atau validasi server. Paket Plus demo juga menyembunyikan banner iklan.
- F9 (Riwayat Nobar): DIHAPUS bersama Nobar.
- Tambahan: riwayat chatbot AI disimpan per akun (maksimal 200 pesan, bisa dihapus dari halaman chat), halaman tiket resmi per film, halaman bioskop terdekat dengan daftar + peta ilustrasi bertitik (tanpa API key), carousel **film yang sedang tayang di bioskop**, dan rekomendasi tempat menonton resmi dari TMDB pada detail film maupun jawaban AI.

## Halaman Bioskop Terdekat (tanpa API key)
Halaman ini **tidak memerlukan API key peta**. Peta digambar lokal oleh `ui/CinemaMapView` sebagai ilustrasi bertema oranye, lengkap dengan titik nomor bioskop yang bisa diketuk. Daftar bioskop memakai contoh data area Jakarta; jarak dihitung dari lokasi perangkat jika izin lokasi aktif dan daftar diurutkan dari yang terdekat.

Tombol **Rute**, **Buka di Maps**, dan **Cari bioskop** membuka aplikasi/browser Google Maps melalui Intent biasa (tanpa Maps SDK/API key). Jika ingin data bioskop real-time dari seluruh wilayah, integrasi Google Places API dapat ditambahkan kembali nanti.

## Iklan AdMob (mode uji)
Project memakai **ID uji resmi Google**: app ID `ca-app-pub-3940256099942544~3347511713` dan banner `ca-app-pub-3940256099942544/6300978111`. Ganti keduanya dengan ID produksi sebelum rilis (manifest dan `utils/AdsHelper.java`). Banner disembunyikan otomatis jika `plus` bernilai `true` pada preferensi `features_<userId>`.

## Uji manual
1. Login atau daftar, buka halaman utama, pastikan ikon/logo, sapaan, carousel film yang sedang tayang di bioskop, dan menu cepat tampil.
2. Filter komedi dan 101–120 menit; buka detail hasil.
3. Pilih genre: daftar film (poster, skor, sinopsis) harus muncul dari TMDB; tekan "Muat lebih banyak"; matikan internet dan buka lagi untuk melihat data tersimpan.
4. Buka AI Rekomendasi, ketik "film komedi" atau pilih chip; hasilnya film asli dari TMDB dan baris "Tonton di" berisi platform resmi jika tersedia. Periksa kuota harian (Gratis 5, Plus 50). Keluar dari halaman chat, buka lagi, pastikan riwayat muncul; coba tombol "Hapus".
5. Buka detail film, coba "Tonton di mana" (Netflix, Prime Video, Disney+ Hotstar, Vidio, Viu, HBO Max, WeTV, iQIYI, Catchplay, Apple TV, JustWatch). Pastikan setiap pilihan membuka browser/aplikasi.
6. Buka halaman bioskop terdekat; izinkan lokasi. Peta ilustrasi beserta titik nomor bioskop harus tampil tanpa API key. Ketuk titik atau kartu bioskop untuk membuka rute.
7. Ubah paket demo Plus dan cek batas AI serta hilangnya banner iklan di Home/detail/daftar film.
8. Pastikan banner AdMob hanya muncul untuk paket Gratis.

`gradlew assembleDebug` berhasil dijalankan pada lingkungan pengembangan ini (JDK dari Android Studio JBR). Pengujian pada perangkat/emulator dan validasi ketersediaan tiket/streaming per wilayah tetap perlu dilakukan manual.

## Patch login/home
Pemulihan sesi pada MainActivity, pembersihan task saat login, pencegahan pengalihan berulang pada sesi tidak valid, dan pemuatan ikon home dengan AppCompat serta ripple eksplisit. XML dan ID diperiksa statis. Build dan pengujian perangkat belum dilakukan; jika crash berlanjut, periksa FATAL EXCEPTION pada Logcat.

## Data film dari TMDB (WAJIB diisi API key)
Daftar film kini diambil dari The Movie Database (https://www.themoviedb.org), bukan data contoh lagi: poster, judul, tahun, sinopsis Bahasa Indonesia, skor, dan durasi.

1. Daftar akun gratis di themoviedb.org, lalu buka Settings > API dan buat **API Key (v3 auth)**.
2. Buka `local.properties` di root proyek, isi baris `TMDB_API_KEY=` dengan key tersebut (file ini tidak ikut ke Git).
3. Gradle Sync lalu jalankan. Tanpa key, aplikasi menampilkan pesan "API key TMDB belum diisi" dan hanya menampilkan data yang sudah tersimpan.

Cara kerja: film dari API disimpan ke SQLite (cache) dengan ID yang sama dengan ID TMDB, sehingga favorit dan rating tetap berfungsi dan data tetap bisa dilihat saat offline. Database versi lama otomatis dimigrasi: film contoh dan favorit/rating lamanya dibuang, akun pengguna tetap ada. Poster dimuat dengan Glide.

Atribusi (wajib oleh TMDB): "Produk ini menggunakan TMDB API tetapi tidak didukung atau disertifikasi oleh TMDB." (sudah ada di halaman utama).
