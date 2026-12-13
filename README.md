# FUN DRAMA — Platform Streaming Drama China Premium

## Ringkasan Arsitektur
- **Platform**: Android (Kotlin, Jetpack Compose, Material 3, Navigation Compose)
- **Backend & Database**: Firebase Firestore + Firebase Authentication (Google Sign-In via Credential Manager)
- **Pemutar Video**: Jetpack Media3 ExoPlayer (HLS `.m3u8`, DASH `.mpd`, MP4, multi-resolusi, subtitle WebVTT, Picture-in-Picture, layar penuh, auto-next, lanjutkan menonton)
- **Pembayaran VIP**: Transaksi WhatsApp manual (`081265159767`) dengan verifikasi Admin sebelum aktivasi akses VIP (`Mingguan Rp50.000`, `Bulanan Rp250.000`, `Tahunan Rp750.000`).

## Konfigurasi Secrets & API Penyedia Drama
Jangan menaruh kunci API atau hash rahasia di kode sumber. Tambahkan variabel berikut pada panel **Secrets** di AI Studio (atau file `.env` lokal yang diabaikan Git):
- `DRAMA_PROVIDER` — Nama penyedia API drama berlisensi resmi
- `DRAMA_API_BASE_URL` — Base URL HTTPS penyedia API
- `DRAMA_API_KEY` — API key dari penyedia resmi
- `ADMIN_ACCESS_HASH` — Hash SHA-256 opsional untuk kode akses panel admin

## Penggunaan Panel Admin
1. Masuk ke aplikasi menggunakan akun Google Administrator terotorisasi.
2. Ketuk ikon gembok/panel kecil di sudut kiri bawah bilah navigasi bawah.
3. Masukkan kode akses admin (pada pemakaian perdana pemilik aplikasi, kode yang dimasukkan akan didaftarkan sebagai hash SHA-256 ke Firestore).
4. Kelola katalog drama, episode & tautan video, verifikasi bukti pembayaran WhatsApp, status VIP pengguna, integrasi API eksternal, pengaturan global, dan log audit.

## Pengujian & Deployment Firestore
- Kompilasi & unit test lokal: `./gradlew :app:testDebugUnitTest`
- Aturan keamanan Firestore tersedia di `firestore.rules` dan skema di `firebase-blueprint.json`.
