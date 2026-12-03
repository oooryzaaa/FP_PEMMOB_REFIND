# ReFind — AI-Powered Lost & Found

Aplikasi Android (Java) untuk melaporkan, menemukan, dan mengembalikan barang hilang.
FP PEMMOB — bagian 2: **flow aplikasi, rancangan database & arsitektur, UI/UX, scaffold project**.

Fitur utama:
1. Lost & Found Reporting (foto dari kamera atau galeri, kategori, warna, deskripsi, waktu, lokasi).
2. AI Object Recognition & Matching — ML Kit Image Labeling + warna dominan + skor kemiripan.
3. GPS & OpenStreetMap (osmdroid) — pin GPS, geser pin di peta, marker laporan, navigasi ke aplikasi peta.
4. NFC Item Identification — daftarkan barang + tulis/baca tag NFC.
5. Smart Matching Notification — notifikasi in-app realtime (Firestore listener).
6. Item Claim & Verification — pertanyaan rahasia (maks 3 percobaan) + fingerprint
   (`BiometricPrompt`) saat serah terima.

> 4 sensor yang dipakai: **GPS, kamera, NFC, fingerprint**.

## Struktur Repository

```
FP-PEMMOB/
├── docs/
│   ├── 01-flow-aplikasi.md          # 8 flowchart + sitemap + state
│   ├── 02-database-arsitektur.md    # Firestore, ERD, arsitektur MVVM
│   └── 03-uiux-design.md            # design system + wireframe semua layar
├── mockups/
│   └── refind-mockup.html           # mockup interaktif (buka di browser)
├── firebase/
│   ├── firestore.rules
│   └── storage.rules
├── gradle/, gradlew, settings.gradle, build.gradle
└── app/                             # project Android Java
    └── src/main/
        ├── java/com/refind/app/
        │   ├── data/{model,repository}
        │   ├── ml/{ImageFeatureAnalyzer,SimilarityScorer}
        │   ├── sensor/{LocationHelper,NfcHelper,BiometricHelper}
        │   ├── ui/... (activity, fragment, viewmodel, adapter)
        │   └── util/
        └── res/ (layout, drawable, values, menu)
```

Mockup live: https://refind-pemmob.surge.sh
Mockup lokal: `mockups/refind-mockup.html` (bisa dibuka offline).
Deploy ulang ke Surge: `mockups/deploy-surge.ps1` (instruksi di komentar script).

## Dokumen Siap Unduh

- [Rancangan lengkap - DOCX](exports/ReFind-Rancangan-FP-PEMMOB.docx)
- [Rancangan lengkap - PDF](exports/ReFind-Rancangan-FP-PEMMOB.pdf)

Isi: cover, flow aplikasi, struktur database & arsitektur, UI/UX, dan lampiran diagram.

## Alur Kerja Tim

- Daftar penugasan: https://github.com/oooryzaaa/FP_PEMMOB_REFIND/issues
  - Desain Figma: filter label `figma`
  - Aplikasi Android: filter label `aplikasi`
- Checklist keseluruhan: issue **#14 [Tracking] Daftar penugasan FP PEMMOB**
- Setiap tugas dikerjakan di branch sendiri, lalu merge lewat Pull Request.
- Aturan lengkap ada di [CONTRIBUTING.md](CONTRIBUTING.md).

## 1. Buka Project

1. Android Studio → **Open** → pilih folder `FP-PEMMOB`.
2. Tunggu Gradle sync. Project memakai Gradle wrapper 9.6.0 + AGP 9.4.1
   (sama seperti project Pemmob lain di laptop ini).
3. `local.properties` sudah dibuat berisi `sdk.dir` mesin ini. Jika pindah komputer,
   Android Studio akan membuat ulang otomatis.

## 2. Setup Firebase (wajib sebelum run)

1. Buka [Firebase Console](https://console.firebase.google.com) → **Add project**
   (mis. `refind-app`), Google Analytics opsional.
2. Di project → **Add app** → **Android**:
   - Package name: `com.refind.app`
   - Nama app: `ReFind`
3. Download **google-services.json**, lalu letakkan di:
   ```
   app/google-services.json
   ```
   (Tidak ada di repo karena berisi kredensial. Contoh format ada di
   `app/google-services.json.example`.)
4. **Authentication** → Sign-in method → aktifkan **Email/Password**.
5. **Firestore Database** → Create database (mode production / test).
6. Buka tab **Rules**, tempel isi `firebase/firestore.rules`, lalu Publish.
7. **Storage** → Get started → Rules → tempel `firebase/storage.rules` → Publish.

Tanpa `google-services.json`, aplikasi menampilkan dialog
"Firebase belum dikonfigurasi" saat dibuka — ini disengaja agar build tetap jalan.

## 3. Peta (OpenStreetMap — tanpa API key)

Peta memakai **osmdroid** dengan tile OpenStreetMap (`TileSourceFactory.MAPNIK`).
Tidak perlu API key atau billing account. Aplikasi hanya butuh internet untuk memuat
tile, dan atribusi `© OpenStreetMap contributors` ditampilkan otomatis lewat
`CopyrightOverlay`. Tile yang sudah pernah dimuat tersimpan di cache osmdroid.

## 4. Build & Run

```bash
# Windows
gradlew.bat :app:assembleDebug
gradlew.bat :app:installDebug
```

Atau langsung tombol **Run** di Android Studio.

Status build: `gradlew.bat :app:assembleDebug` sudah diverifikasi **BUILD SUCCESSFUL**
(Gradle 9.6.0 + AGP 9.4.1, compileSdk 37).

Catatan:
- **ML Kit Image Labeling** mengunduh model saat pertama kali dipakai (butuh internet).
- **NFC** hanya berfungsi di HP fisik. Di emulator, gunakan tombol **Simulasikan scan**
  dan **Simulasikan tulis tag**.
- **Fingerprint** memakai `BiometricPrompt`; jika device/emulator tidak punya biometrik
  terdaftar, aplikasi menampilkan konfirmasi dialog sebagai fallback demo.

## 5. Alur Demo yang Disarankan

1. Register akun A (pemilik) → dashboard.
2. Dashboard → **Barang Saya** → Daftarkan barang → aktifkan NFC → simulasikan tulis tag.
3. Dashboard → **Lapor Hilang** → isi dompet hitam + foto + lokasi → simpan.
4. Logout → register akun B (penemu) → **Lapor Temuan** dengan nama/kategori/warna mirip,
   isi pertanyaan verifikasi (mis. "Apa warna dompetnya?" jawaban "Hitam") → simpan.
5. Akun A menerima notifikasi kandidat match → buka detail → **Ini Barang Saya** →
   jawab pertanyaan → fingerprint → klaim disetujui.
6. Akun B membuka detail laporan temuannya → **Konfirmasi Serah Terima** → fingerprint →
   status barang menjadi `RETURNED`.
7. Coba juga **Scan NFC** (simulasi) pada barang yang sudah didaftarkan.

## 6. Catatan Rancangan (jujur untuk laporan)

- Matching berjalan di klien pembuat laporan, tanpa Cloud Functions; kandidat dibatasi
  20 laporan terbaru. Skor disimpan di dokumen `matches`.
- Jawaban verifikasi klaim tersimpan di Firestore dan dapat dibaca klien lain — untuk
  produksi harus dipindah ke server/Cloud Function.
- Notifikasi saat ini in-app realtime. FCM push disiapkan sebagai enhancement.
- Rules Firestore bersifat demo-grade, bukan produksi.
- AI memakai ML Kit Image Labeling on-device + heuristik warna/teks/lokasi, bukan model
  embedding khusus.

Detail lengkap ada di `docs/`.
