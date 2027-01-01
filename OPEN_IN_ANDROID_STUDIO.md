# Membuka proyek di Android Studio

## Yang dibutuhkan

- **Android Studio Rabbit 3 (2026.2.3)** versi stabil. Rabbit 2 (2026.2.2) juga bisa. Versi yang lebih lama tidak bisa membuka proyek ini, karena proyek memakai Android Gradle Plugin 9.5.3.
- JDK tidak perlu dipasang. Pakai JDK bawaan Android Studio.
- Internet untuk sync pertama.

Buka **Tools > SDK Manager**, lalu pasang:

| Tab | Paket |
| --- | --- |
| SDK Platforms | Android SDK Platform **37.1** (centang **Show Package Details** untuk melihatnya) |
| SDK Tools | Android SDK Build-Tools **36.0.0** |
| SDK Tools | Android SDK Platform-Tools |
| SDK Tools | Android Emulator, kalau tidak memakai HP |
| SDK Platforms | System image API 36 Google APIs, kalau memakai emulator |

## Membuka dan menjalankan

1. Clone repo ke folder yang pendek, misalnya `C:\dev\fillin`. Pindah ke branch yang disebut di `PROGRESS.md`.
2. Di Android Studio pilih **File > Open**, lalu pilih folder utama, yaitu folder yang berisi `settings.gradle.kts`.
3. Tunggu sync selesai. Android Studio membuat `local.properties` dengan `sdk.dir` sendiri.
4. Pilih konfigurasi **app**, pilih HP atau emulator, lalu tekan **Run**.

Build debug selalu memakai ID iklan contoh dari Google. Tidak ada kunci atau file lain yang perlu diisi.

## Perintah di terminal

```
gradlew assembleDebug
gradlew test lint assembleDebug
gradlew :tools:generatePuzzles --count 240 --seed 2027
```

Perbandingan gambar layar (`-Pscreenshots=verify`) dijalankan otomatis di GitHub Actions. Di Windows hasil gambarnya bisa berbeda sedikit, jadi tidak perlu dijalankan sendiri.

## ID iklan, keystore, dan kebijakan privasi

Isi `local.properties` di folder utama. File ini tidak ikut ke Git. Nama yang sama juga boleh dipakai sebagai environment variable.

```
ADMOB_APP_ID=ca-app-pub-...~...
ADMOB_BANNER_ID=ca-app-pub-.../...
ADMOB_INTERSTITIAL_ID=ca-app-pub-.../...
ADMOB_REWARDED_ID=ca-app-pub-.../...
ADMOB_NATIVE_ID=ca-app-pub-.../...
ADMOB_APP_OPEN_ID=ca-app-pub-.../...

RELEASE_STORE_FILE=C:/kunci/fillin.jks
RELEASE_STORE_PASSWORD=...
RELEASE_KEY_ALIAS=...
RELEASE_KEY_PASSWORD=...

PRIVACY_POLICY_URL=https://...
```

- Pakai garis miring `/` di `RELEASE_STORE_FILE`, juga di Windows. Simpan keystore di luar folder proyek dan buat cadangannya.
- Kalau ada yang kosong atau masih ID contoh Google, hanya build rilis yang berhenti. Pesannya menyebut nama yang kurang. Sync dan debug tetap jalan.
- Statistik dan laporan crash: taruh `google-services.json` dari Firebase di folder `app`. Tanpa file itu, aplikasi jalan tanpa statistik.

## Membuat App Bundle untuk Play Store

1. Isi semua nilai di atas.
2. Jalankan `gradlew bundleRelease` di terminal Android Studio.
3. Ambil hasilnya di `app/build/outputs/bundle/release/app-release.aab`. File ini sudah ditandatangani.

Jangan pakai **Build > Generate Signed App Bundle** dengan kunci lain, karena proyek sudah mengambil kunci dari `local.properties`. Naikkan `versionCode` di `app/build.gradle.kts` setiap kali mengunggah.

## Lima masalah sync yang paling mungkin

1. **"The project is using an incompatible version (AGP 9.5.3) of the Android Gradle plugin".** Android Studio terlalu lama. Perbarui lewat **Help > Check for Updates** ke Rabbit 2 atau lebih baru. Jangan turunkan versi AGP.
2. **"SDK location not found".** Buat `local.properties` di folder utama berisi satu baris, misalnya `sdk.dir=C\:\\Users\\nama\\AppData\\Local\\Android\\Sdk`. Lokasinya terlihat di SDK Manager.
3. **"Failed to find target with hash string 'android-37.1'" atau "licenses have not been accepted".** Buka SDK Manager, pasang Platform 37.1 dan Build-Tools 36.0.0, lalu setujui lisensinya di sana.
4. **"Gradle requires JVM 17 or later" atau "Unsupported class file major version".** Buka **Settings > Build, Execution, Deployment > Build Tools > Gradle**. Di **Gradle JDK** pilih JDK bawaan (jbr-21).
5. **"Could not resolve ..." atau "Received status code 429".** Internet, proxy, atau mode offline. Matikan **Offline Mode** di panel Gradle, cek proxy di **Settings > HTTP Proxy**, tunggu beberapa menit, lalu sync lagi. Repo hanya memakai Google, Maven Central, dan Gradle Plugin Portal.
