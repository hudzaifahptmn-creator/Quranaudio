# Cara Membuat File APK QURAN AUDIO – MUSLIM PRO dari HP Android (Via GitHub)

Proyek ini sudah terhubung langsung ke aplikasi Anda:
**https://red-moon-c348.hudzaifahptmn.workers.dev/**

Dan sudah dilengkapi sistem **Alarm Azan Native Android (`AlarmManager`)** sehingga azan tetap berbunyi tepat waktu **meskipun aplikasi ditutup atau HP di-restart**.

## Langkah di HP Android (Tanpa Laptop)
1. Ekstrak file `quran_audio_android_apk_github.zip` di File Manager HP.
2. Buka **github.com** di Chrome HP → login → buat repository baru (contoh: `quran-audio-apk`, pilih **Public** agar mudah download APK).
3. Upload semua file dan folder hasil ekstrak ke repository GitHub tersebut (termasuk folder `.github/workflows/build-apk.yml`).
   - *Opsional*: Jika ingin suara azan asli (bukan nada alarm bawaan HP), masukkan 1 file MP3 azan ke dalam folder `app/src/main/res/raw/` dan beri nama **`adhan.mp3`**.
4. Buka tab **Actions** di repository GitHub Anda → tunggu proses **Build Android APK** sampai centang hijau (sekitar 2 menit).
5. Klik workflow yang sudah hijau → gulir ke bagian **Artifacts** → tekan **`QuranAudio-MuslimPro-APK`** untuk mengunduh file `.apk`.
6. Ekstrak ZIP hasil download dari GitHub, lalu install **`app-debug.apk`** di HP Anda.
7. Saat pertama dibuka, **Izinkan Notifikasi**, **Izinkan Lokasi**, dan **Izinkan Alarm & Pengingat** (Schedule Exact Alarm).
