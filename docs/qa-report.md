# Laporan Pengujian QA — ReFind (AI-Powered Lost & Found)

- **Tanggal pengujian:** 8 Desember 2026
- **Branch & Commit:** `main` @ `32ce5ea` (setelah merge PR #37 Supabase Storage)
- **Target Build:** `app-debug.apk` (`58,69 MB`, compileSdk 37, minSdk 24, Java 11)
- **Perangkat Uji Fisik:** **Samsung Galaxy S24 (`SM-S921B`) — Android 16 (SDK 36)** via ADB USB
- **Kumpulan Aset Demo (18 PNG + 4 Slide Perbandingan + 2 Figma + 3 MP4):** [`demo-assets/`](../demo-assets/README.md)

---

## 1. Ringkasan Status Pengujian

| Kategori Pengujian | Metode / Perangkat | Hasil | Status |
|---|---|---|---|
| Build Debug APK (`:app:assembleDebug`) | Gradle 9.6.0 / AGP 9.4.1 | Sukses (31s), Google Services & BuildConfig terproses | ✅ LULUS |
| Unit Test Aplikasi (`:app:testDebugUnitTest`) | JUnit 4 | **16 / 16 lulus** (0 gagal, 0 error) | ✅ LULUS |
| Firestore Security Rules (`#21`) | Firestore Emulator (`rules.test.mjs`) | **33 / 33 lulus** (0 gagal) | ✅ LULUS |
| Live Supabase Storage Smoke Test | HTTP POST/GET (`refind-photos`) | **5 / 5 skenario lulus** (upload, public URL, RLS & MIME guard) | ✅ LULUS |
| Live Firebase Auth & Firestore Connectivity | REST probe proyek `refind-app-60e0f` | **2 / 2 skenario lulus** (Auth aktif, unauth read ditolak `403`) | ✅ LULUS |
| Uji HP Fisik — Walkthrough 18 Layar & Logcat | **Samsung Galaxy S24 (Android 16)** | **18 / 18 layar berjalan normal, 0 crash, 0 error logcat** | ✅ LULUS |
| Uji HP Fisik — Interaksi 2 Akun (Match, Klaim, Fingerprint & Tap Stiker NFC) | 2 HP Android (A = Pemilik, B = Penemu) | Uji lintas 2 akun bersama tim | ⏳ TERTUNDA |

---

## 2. Hasil Uji Nyata di HP Fisik (Samsung Galaxy S24 — Android 16)

Aplikasi di-install via `adb install -r` dan diuji secara real-time dengan data akun asli serta pantauan `logcat` (`AndroidRuntime:E`, `Firestore:E`, `FirebaseAuth:E`, `StorageUtils:E`).

| # | Fitur / Layar | Pengamatan Aktual di Samsung Galaxy S24 | Bukti Aset | Status |
|---|---|---|---|---|
| 1 | **Auth & Beranda** | Login tersimpan otomatis, sapaan & avatar profil tampil, grid 4 aksi cepat sejajar, badge `Laporan aktif: 2`, floating pill bottom nav + tombol Scan magenta tampil presisi. | [`01_beranda.png`](../demo-assets/screenshots/01_beranda.png) | ✅ LULUS |
| 2 | **Kamera + Supabase Storage + Glide** | 2 foto laporan asli (*Camera sony* & *Remot Kipas*) serta foto di *Barang saya* sukses terunggah ke Supabase dan termuat tajam. | [`01_beranda.png`](../demo-assets/screenshots/01_beranda.png), [`03_detail_laporan.png`](../demo-assets/screenshots/03_detail_laporan.png) | ✅ LULUS |
| 3 | **Daftar Laporan & Filter** | Daftar laporan tampil lengkap dengan chip filter (*Semua / Hilang / Temuan*), status chip (*Temuan / Hilang / Aktif*), dan kolom pencarian real-time. | [`02_daftar_laporan.png`](../demo-assets/screenshots/02_daftar_laporan.png) | ✅ LULUS |
| 4 | **Detail Laporan & Privasi** | Foto besar tampil penuh, metadata lengkap, peta OpenStreetMap tertanam akurat, dan banner privasi verifikasi tampil. | [`03_detail_laporan.png`](../demo-assets/screenshots/03_detail_laporan.png), [`04_detail_laporan_peta.png`](../demo-assets/screenshots/04_detail_laporan_peta.png) | ✅ LULUS |
| 5 | **GPS + Reverse Geocoding (`Geocoder`)** | Koordinat GPS terbaca (`-7.28879, 112.79710`) dan otomatis terisi alamat lengkap kawasan Kampus ITS / Sukolilo, Surabaya. | [`08_form_lapor_temuan_verifikasi.png`](../demo-assets/screenshots/08_form_lapor_temuan_verifikasi.png) | ✅ LULUS |
| 6 | **Peta Temuan (OpenStreetMap)** | Tile peta Surabaya/ITS termuat cepat, marker laporan tampil akurat, tombol *Lokasi saya* dan atribusi `© OpenStreetMap contributors` terlihat jelas. | [`05_peta_temuan.png`](../demo-assets/screenshots/05_peta_temuan.png) | ✅ LULUS |
| 7 | **Form Lapor Hilang & Temuan** | 6 chip kategori, hint ML Kit, prompt stiker NFC, pemilih waktu & lokasi, serta panel pertanyaan verifikasi klaim tampil sesuai desain Figma & revisi microcopy PR #35. | [`06_form_lapor_hilang.png`](../demo-assets/screenshots/06_form_lapor_hilang.png), [`07_form_lapor_temuan.png`](../demo-assets/screenshots/07_form_lapor_temuan.png) | ✅ LULUS |
| 8 | **Barang Saya & Form Daftar Barang (NFC)** | Menampilkan barang terdaftar beserta foto dan status `NFC tersedia`, serta form pendaftaran barang baru (`ItemFormActivity`). | [`09_barang_saya_nfc.png`](../demo-assets/screenshots/09_barang_saya_nfc.png), [`16_form_barang_nfc.png`](../demo-assets/screenshots/16_form_barang_nfc.png) | ✅ LULUS |
| 9 | **Scan NFC (Mati, Aktif & Simulasi)** | Mendeteksi status NFC mati (`NFC belum aktif`), NFC aktif (`Dekatkan HP ke stiker` + animasi pulse), dan dialog *Simulasikan scan* (`ID tag`). | [`10_scan_nfc.png`](../demo-assets/screenshots/10_scan_nfc.png), [`17_scan_nfc_aktif.png`](../demo-assets/screenshots/17_scan_nfc_aktif.png), [`18_scan_nfc_simulasi.png`](../demo-assets/screenshots/18_scan_nfc_simulasi.png) | ✅ LULUS |
| 10 | **Pencarian Real-time, PhotoPicker & Pilih Lokasi Peta** | Pencarian `"sony"` langsung menyaring kartu secara instan; bottom sheet *PhotoPicker* (*Ambil foto* / *Pilih dari galeri*) dan `LocationPickerActivity` (peta ITS interaktif + tombol *Gunakan lokasi saya* & *Simpan lokasi*) berfungsi mulus. | [`13_pencarian_laporan.png`](../demo-assets/screenshots/13_pencarian_laporan.png), [`14_photo_picker_sheet.png`](../demo-assets/screenshots/14_photo_picker_sheet.png), [`15_pilih_lokasi_peta.png`](../demo-assets/screenshots/15_pilih_lokasi_peta.png) | ✅ LULUS |
| 11 | **Notifikasi & Profil** | Empty state Notifikasi rapi; Profil menampilkan avatar, akun, menu navigasi, tombol keluar, dan versi aplikasi. | [`11_notifikasi.png`](../demo-assets/screenshots/11_notifikasi.png), [`12_profil.png`](../demo-assets/screenshots/12_profil.png) | ✅ LULUS |
| 12 | **Keamanan Activity Manifest (Live)** | Pemanggilan langsung `MainActivity` dari luar ditolak Android (`SecurityException: not exported`), memastikan hanya `SplashActivity` yang menjadi entry point. | Logcat | ✅ LULUS |
| 13 | **Stabilitas & Logcat** | Selama navigasi 18 layar & perekaman 3 klip video MP4: **0 crash, 0 error Firestore, 0 error Auth, 0 error StorageUtils**. | [`clip_01`](../demo-assets/videos/clip_01_beranda_laporan_peta.mp4), [`clip_02`](../demo-assets/videos/clip_02_form_nfc_profil.mp4), [`clip_03`](../demo-assets/videos/clip_03_pencarian_lokasi_nfc.mp4) | ✅ LULUS |

---

## 3. Hasil Automated Unit Tests (16/16 Lulus)

Dijalankan melalui `.\gradlew.bat :app:testDebugUnitTest`:

- **`SimilarityScorerTest`** ([`SimilarityScorerTest.java`](../app/src/test/java/com/refind/app/ml/SimilarityScorerTest.java)) — **7/7 PASS** (`0.042s`)
  - `matchingLostAndFoundScoresAboveThresholdWithReasons`
  - `scoreWithoutFinderPhotoIsLowerThanWithMatchingPhoto`
  - `scoreIsSymmetricRegardlessOfArgumentOrder`
  - `unrelatedItemsScoreBelowThreshold`
  - `colorNameAliasesMatchWithoutHex`
  - `nullOrEmptyFieldsDoNotThrow`
  - `formatDistanceHandlesMetersAndKilometers`
- **`ReportSearchFilterTest`** ([`ReportSearchFilterTest.java`](../app/src/test/java/com/refind/app/ui/report/ReportSearchFilterTest.java)) — **6/6 PASS** (`0.007s`)
  - `emptyOrBlankQueryReturnsSourceList`
  - `matchesCategoryColorAndLocation`
  - `extraWhitespaceIsIgnoredAndAllWordsMustMatch`
  - `nullSourceStaysNull`
  - `matchesNameAndDescriptionCaseInsensitive`
  - `normalizeCollapsesWhitespace`
- **`AnswerNormalizerTest`** ([`AnswerNormalizerTest.java`](../app/src/test/java/com/refind/app/util/AnswerNormalizerTest.java)) — **3/3 PASS** (`0.004s`)
  - `trimsAndLowercases`
  - `nullBecomesEmpty`
  - `usesRootLocale`

---

## 4. Hasil Firestore Security Rules (33/33 Lulus)

Lihat laporan detail di [`docs/security-rules-test.md`](security-rules-test.md) dan skrip uji di [`firebase/test/rules.test.mjs`](../firebase/test/rules.test.mjs):
- 16 kasus wajib keamanan + 17 kasus regresi alur aplikasi lulus (0 gagal).

---

## 5. Hasil Live Backend Smoke Tests (Cloud)

### 5.1 Supabase Storage (Bucket `refind-photos`) — 5/5 Lulus
| # | Skenario | Hasil Aktual | Status |
|---|---|---|---|
| 1 | Upload JPEG ke `reports/qa-smoke/*.jpg` | `HTTP 200` | ✅ PASS |
| 2 | Akses URL publik JPEG hasil upload | `HTTP 200` (`image/jpeg`) | ✅ PASS |
| 3 | Upload JPEG ke `items/qa-smoke/*.jpg` | `HTTP 200` | ✅ PASS |
| 4 | Upload ke path ilegal (`unauthorized/*.jpg`) | `HTTP 400` (ditolak RLS) | ✅ PASS |
| 5 | Upload MIME non-JPEG (`text/plain`) | `HTTP 400` (ditolak bucket) | ✅ PASS |

### 5.2 Firebase (`refind-app-60e0f`) — 2/2 Lulus
| # | Skenario | Hasil Aktual | Status |
|---|---|---|---|
| 1 | Probe Firebase Auth Email/Password | `HTTP 400` (`INVALID_LOGIN_CREDENTIALS`) — endpoint aktif | ✅ PASS |
| 2 | Baca koleksi `/reports` tanpa login | `HTTP 403` (`PERMISSION_DENIED`) — rules aktif | ✅ PASS |

---

## 6. Sisa Uji 2 Akun (Bersama Tim)

- [ ] **AI Matching 2 Akun:** Akun kedua membuat laporan lawan jenis barang mirip → cek notifikasi kandidat match, skor `%`, chip alasan kecocokan, dan pin kedua di Detail Kandidat.
- [ ] **Klaim + Fingerprint 2 Akun (#20):** Pemilik uji jawaban salah 1× lalu benar → `BiometricPrompt` pemilik (`APPROVED`/`CLAIMED`) → Penemu klik *Serah terima* + `BiometricPrompt` penemu (`COMPLETED`/`RETURNED`).
- [ ] **Tap Stiker NFC Fisik (#19):** Aktifkan toggle NFC di HP → tulis stiker dari *Barang Saya* → scan dari HP teman.
- [ ] **Konfirmasi Publish Rules (#21):** Pastikan `firebase/firestore.rules` versi PR #34 sudah di-Publish di Firebase Console.
