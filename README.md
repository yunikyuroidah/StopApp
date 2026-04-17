# StopApp (Stop Sosmed)

StopApp adalah aplikasi Flutter untuk membantu membatasi penggunaan media sosial.
Aplikasi ini memantau durasi pemakaian app target di Android, memberi pengingat saat 30 menit, dan melakukan auto-exit ke Home saat 60 menit.

## Ringkasan Fitur

- Monitoring real-time aplikasi target (Instagram, TikTok, Facebook).
- Reminder notifikasi saat total penggunaan mencapai 30 menit.
- Auto-exit ke Home saat penggunaan mencapai 60 menit.
- Reset otomatis setiap hari.
- Tombol kontrol dari UI: mulai/stop monitoring, buka pengaturan izin, reset hari ini.

## Cara Kerja

Arsitektur utama:

1. Flutter UI mengirim perintah lewat MethodChannel `stop_sosmed/control`.
2. `MainActivity` menerima perintah seperti start, stop, getStatus, dan open settings.
3. `AppMonitorService` berjalan sebagai foreground service dan melakukan tick setiap 5 detik.
4. Service mendeteksi app yang aktif via `UsageStatsManager`, menambah total waktu jika app termasuk target.
5. Saat mencapai ambang batas:
	 - 30 menit: kirim notifikasi reminder.
	 - 60 menit: minta `SosmedAccessibilityService` menjalankan `GLOBAL_ACTION_HOME`.
6. Data status disimpan lokal menggunakan SharedPreferences.

## Teknologi dan Dependency

- Flutter (Dart)
- Kotlin (Android native services)
- Dependency utama:
	- `flutter`
	- `cupertino_icons`

Tidak menggunakan state-management eksternal atau database; penyimpanan memakai SharedPreferences.

## Prasyarat

- Flutter SDK `>=3.1.0 <4.0.0`
- JDK 17
- Android SDK (disarankan platform Android 36)
- Android Build Tools 35.0.0 (atau sesuaikan konfigurasi jika memakai versi lain)
- Perangkat Android (emulator/device) dengan izin Usage Access dan Accessibility dapat diaktifkan

## Menjalankan Proyek

1. Install dependency Flutter:

	 ```bash
	 flutter pub get
	 ```

2. Jika muncul error build tools 35.0.0 belum tersedia, install build tools tersebut:

	 ```bash
	 sdkmanager "build-tools;35.0.0"
	 ```

	 Jika `sdkmanager` belum ada di PATH, jalankan dari folder cmdline-tools Android SDK.

3. Jalankan aplikasi:

	 ```bash
	 flutter run
	 ```

4. Di dalam aplikasi:
	 - Buka `Buka Usage Access`, lalu aktifkan izin akses penggunaan.
	 - Buka `Buka Aksesibilitas`, lalu aktifkan service StopApp.
	 - Tekan `Mulai Monitoring`.

## Build APK

```bash
flutter build apk --release
```

Catatan: konfigurasi release saat ini masih memakai debug signing key di Gradle, jadi sebaiknya diganti sebelum distribusi produksi.

## Konfigurasi Default Saat Ini

Nilai bawaan masih hardcoded di `AppMonitorService.kt`:

- Target app:
	- `com.instagram.android`
	- `com.zhiliaoapp.musically`
	- `com.facebook.katana`
- Reminder: 30 menit
- Auto-exit: 60 menit

## Pengujian

```bash
flutter test
```

Saat ini tersedia basic widget test untuk memastikan halaman utama tampil.

## Troubleshooting Cepat

- Build gagal karena build tools:
	- Gejala: `Failed to find Build Tools revision 35.0.0`
	- Solusi: install build tools 35.0.0 atau sesuaikan konfigurasi Gradle.
- Waktu tidak bertambah:
	- Pastikan izin Usage Access sudah aktif.
- Auto-exit tidak berjalan:
	- Pastikan Accessibility Service untuk StopApp sudah aktif.
