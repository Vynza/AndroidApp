# VYNZA Android

Klien Android untuk katalog, akun dan pemutaran VYNZA. Antarmuka menggunakan Kotlin, Jetpack Compose dan Material 3 dengan palet Midnight Violet.

- Masuk atau daftar, ubah profil, cari lagu lewat judul, artis, album dan genre.
- Simpan favorit, buat playlist, tambah atau keluarkan lagu, dan lihat rekomendasi serta riwayat akun.
- Buka pemutar layar penuh atau gunakan pemutar mini. Media3 menjaga audio tetap berjalan di latar belakang dan menyediakan kontrol media sistem.
- Unduh sumber audio ke penyimpanan privat. Menu Koleksi menampilkan unduhan yang tersedia tanpa koneksi.
- Lanjutkan posisi dan sisa antrean yang tersimpan di akun VYNZA. Sinkronisasi menggunakan API yang sama dengan WebApp. Saat terjadi konflik, pilih **Lanjutkan dari akun** untuk memuat revisi terbaru.

## Build debug

Gunakan JDK 17 dan Android SDK Platform serta Build Tools 34. Tetapkan ANDROID_HOME atau sdk.dir di local.properties. Jalankan dari direktori AndroidApp.

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

APK debug ada di app/build/outputs/apk/debug/app-debug.apk. Paket debug memakai ID com.vynza.music.debug. Android Emulator standar menjangkau Backend lokal melalui http://10.0.2.2:8085/api/v1/. Atur host untuk perangkat atau emulator lain saat build dengan `-PvynzaApiUrl=https://your-api.example/api/v1/`. HTTP hanya diizinkan pada varian debug.

## Uji dengan katalog terisolasi

Dari Backend, aktifkan fixture `VYNZA_PREVIEW=1` lalu jalankan `go test -run '^TestPreview$' -count=1 -timeout=13m -v ./cmd/api`. Fixture berjalan di 127.0.0.1:18887 dengan SQLite memori dan empat nada WAV.

```powershell
adb reverse tcp:18887 tcp:18887
.\gradlew.bat :app:assembleDebug -PvynzaApiUrl=http://127.0.0.1:18887/api/v1/
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.vynza.music.debug/com.vynza.music.ui.MainActivity
```

Daftar dengan akun tes, cari album Neon Horizon, putar lagu, tekan Home dan uji kontrol media sistem. Unduh satu lagu, lepas reverse port, buka ulang aplikasi, lalu putar unduhan melalui Koleksi. Hubungkan kembali API untuk memeriksa posisi dan antrean melalui **Lanjutkan dari akun**.

Untuk distribusi, tetapkan `-PvynzaReleaseApiUrl=https://your-api.example/api/v1/` dan gunakan signing key rilis milik VYNZA. Simpan signing key dan kata sandinya di luar repositori.

Lihat [lisensi MIT](LICENSE).
