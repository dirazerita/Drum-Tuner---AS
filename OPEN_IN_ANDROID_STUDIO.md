# Membuka proyek di Android Studio

Panduan ini untuk proyek Drum Tuner di folder ini. Untuk versi debug, kamu tidak perlu mengisi apa pun: tanpa ID iklan, tanpa keystore, tanpa `google-services.json`.

## Yang dibutuhkan

| Bagian | Versi |
| --- | --- |
| Android Studio | Rabbit 3 (2026.2.3) atau yang lebih baru |
| JDK | Pakai bawaan Android Studio. Tidak perlu memasang JDK lain |
| Android SDK Platform | Android 17, API 37.2 |
| Android SDK Build-Tools | Terpasang otomatis saat build pertama |
| Android SDK Platform-Tools | Versi terbaru |
| Perangkat | HP Android 8.0 (API 26) ke atas, atau emulator |
| Internet | Perlu untuk sync dan build pertama |

Pasang paket SDK lewat **Tools > SDK Manager**. Di tab **SDK Platforms**, centang **Show Package Details**, lalu pilih **Android SDK Platform 37.2**. Di tab **SDK Tools**, pilih **Android SDK Platform-Tools** dan, kalau perlu, **Android Emulator**.

## Membuka dan menjalankan

1. Clone repo ini, atau unduh dan ekstrak. Simpan di folder dengan path pendek, misalnya `C:\dev\drum-tuner`.
2. Di Android Studio pilih **File > Open**, lalu pilih folder yang berisi `settings.gradle.kts`.
3. Kalau muncul pertanyaan kepercayaan, pilih **Trust Project**.
4. Tunggu sampai sync selesai. Android Studio membuat `local.properties` sendiri, isinya hanya `sdk.dir`.
5. Pilih konfigurasi **app** di atas, pilih HP atau emulator, lalu tekan **Run**.

Versi debug selalu memakai ID iklan contoh dari Google, jadi aman untuk dicoba. Nada drum sebaiknya diuji di HP asli, karena mikrofon emulator biasanya hanya memberi suara kosong.

## Nilai untuk versi rilis

Tulis di `local.properties`, di folder utama. File ini tidak ikut masuk Git. Ganti nilai contoh di bawah ini dengan milikmu.

```properties
ADMOB_APP_ID=ca-app-pub-XXXXXXXXXXXXXXXX~XXXXXXXXXX
AD_BANNER=ca-app-pub-XXXXXXXXXXXXXXXX/XXXXXXXXXX
AD_INTERSTITIAL=ca-app-pub-XXXXXXXXXXXXXXXX/XXXXXXXXXX
AD_REWARDED=ca-app-pub-XXXXXXXXXXXXXXXX/XXXXXXXXXX
AD_NATIVE=ca-app-pub-XXXXXXXXXXXXXXXX/XXXXXXXXXX
AD_APP_OPEN=ca-app-pub-XXXXXXXXXXXXXXXX/XXXXXXXXXX
PRIVACY_POLICY_URL=https://alamat-kebijakan-privasimu

KEYSTORE_FILE=C:/kunci/drum-tuner-upload.jks
KEYSTORE_PASSWORD=...
KEY_ALIAS=...
KEY_PASSWORD=...
```

Di Windows, tulis path dengan garis miring biasa (`/`). Nama yang sama juga bisa dipakai sebagai environment variable.

`google-services.json` dari Firebase disimpan di folder `app/`. Kalau file itu ada, Analytics dan Crashlytics aktif sendiri. Kalau tidak ada, app tetap jalan tanpa keduanya.

## Membuat App Bundle yang ditandatangani

1. Buat kunci upload: **Build > Generate Signed App Bundle or APK > Android App Bundle > Create new**. Simpan dua salinan di luar folder proyek.
2. Isi semua nilai di atas.
3. Buka **Terminal** di Android Studio dan jalankan:

```
gradlew bundleRelease
```

Di macOS atau Linux, pakai `./gradlew bundleRelease`.

4. Hasilnya ada di `app/build/outputs/bundle/release/app-release.aab`. Simpan juga `app/build/outputs/mapping/release/mapping.txt`.

Kalau ada nilai yang kosong atau masih ID contoh, build berhenti dan menyebut nama nilainya. Ini disengaja.

## Lima masalah sync yang paling mungkin

**1. "The project is using an incompatible version (AGP 9.5.3) of the Android Gradle plugin"**
Android Studio terlalu lama. Perbarui lewat **Help > Check for Updates** ke Rabbit 3 atau yang lebih baru. Jangan menurunkan versi AGP di proyek.

**2. "Failed to find target with hash string 'android-37.2'" atau lisensi SDK belum disetujui**
Buka **Tools > SDK Manager**, pasang **Android SDK Platform 37.2**, dan setujui lisensinya. Lalu pilih **File > Sync Project with Gradle Files**.

**3. "SDK location not found"**
`local.properties` belum ada atau isinya salah. Buat file itu di folder utama dengan satu baris, misalnya `sdk.dir=C\:\\Users\\NamaKamu\\AppData\\Local\\Android\\Sdk`. Lokasi SDK terlihat di bagian atas SDK Manager.

**4. "Could not resolve ..." atau "Received status code 429"**
Unduhan gagal atau servernya membatasi permintaan. Tunggu beberapa menit, lalu sync lagi. Pastikan **Offline mode** di panel Gradle mati. Di jaringan kantor, isi proxy di **Settings > Appearance & Behavior > System Settings > HTTP Proxy**.

**5. "Unsupported class file major version" atau "Gradle requires JVM 17 or later"**
Gradle memakai JDK yang salah. Buka **Settings > Build, Execution, Deployment > Build Tools > Gradle** dan pilih JDK bawaan Android Studio (**jbr**) di **Gradle JDK**.

Kalau masih gagal setelah itu, pilih **File > Invalidate Caches > Invalidate and Restart**, lalu sync sekali lagi.

## Perintah yang berguna

| Perintah | Guna |
| --- | --- |
| `gradlew assembleDebug` | APK debug |
| `gradlew test lint` | Semua tes unit dan pemeriksaan lint |
| `gradlew :app:testDebugUnitTest -Pscreenshots=record` | Membuat ulang gambar layar di `app/src/test/screenshots` |
| `gradlew :devicetest:connectedBenchmarkAndroidTest` | Tes di HP atau emulator. Data app di perangkat itu dihapus dulu |
