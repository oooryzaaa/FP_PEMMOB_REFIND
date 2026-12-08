<p align="center">
  <img src="docs/figma/refind-logo.svg" alt="ReFind" width="116" />
</p>

<p align="center"><b>ReFind — Aplikasi Android Lost &amp; Found berbasis AI Matching, GPS, Kamera, NFC, dan Fingerprint.</b><br/>
Pelaporan barang hilang &amp; temuan dengan analisis foto on-device (ML Kit), peta lokasi OpenStreetMap tanpa API key, identifikasi cepat via NFC tag, notifikasi kecocokan realtime, serta serah terima terverifikasi biometrik.<br/>
<i>"Hilang terlaporkan, ketemu terverifikasi."</i></p>

<p align="center">Final Project · <b>Pemrograman Mobile (FP PEMMOB) 2026</b> · Departemen Teknologi Informasi, FTEIC ITS · Surabaya, Indonesia</p>

<p align="center">
  <img alt="android" src="https://img.shields.io/badge/android-Java%20%C2%B7%20API%2024--37-D81B7A" />
  <img alt="backend" src="https://img.shields.io/badge/backend-Firebase%20Auth%20%2B%20Firestore%20%C2%B7%20Supabase%20Storage-9E0F57" />
  <img alt="ai" src="https://img.shields.io/badge/ai-ML%20Kit%20%2B%20Similarity%20Scorer-7C3AED" />
  <img alt="sensors" src="https://img.shields.io/badge/4%20sensor-GPS%20%C2%B7%20Kamera%20%C2%B7%20NFC%20%C2%B7%20Fingerprint-2563EB" />
  <img alt="maps" src="https://img.shields.io/badge/maps-OpenStreetMap%20(osmdroid)-059669" />
  <img alt="ui" src="https://img.shields.io/badge/ui-Dark%20Magenta%20%C2%B7%20Material%203%20%C2%B7%20Nunito-F472B6" />
  <img alt="tests" src="https://img.shields.io/badge/build-Gradle%209.6%20%C2%B7%2014%20Unit%20Tests-16A34A" />
</p>

<p align="center">
  <a href="https://refind-pemmob.surge.sh">Mockup interaktif</a> ·
  <a href="https://www.figma.com/design/Vr8qgNhJWNVxGWTsZJRZhg/ReFind---UI-Design">Desain Figma</a> ·
  <a href="DESIGN.md">Design system</a> ·
  <a href="#deliverable-dan-dokumentasi">Deliverable</a> ·
  <a href="#alur-demo">Alur demo</a> ·
  <a href="#jalankan-secara-lokal">Jalankan lokal</a> ·
  <a href="#validasi-dan-batasan">Batasan</a>
</p>

![Global Style Matrix ReFind: sistem desain dark magenta dan tipografi Nunito](docs/figma/gsm.png)

> [!NOTE]
> ReFind adalah prototipe aplikasi Android native Java untuk **Final Project Pemrograman Mobile (FP PEMMOB)** Departemen Teknologi Informasi, FTEIC ITS. Kredensial Firebase (`app/google-services.json`) sengaja tidak di-commit ke repositori; tanpa file tersebut aplikasi tetap bisa di-build dan menampilkan dialog petunjuk konfigurasi saat dijalankan. Untuk pengujian di emulator tanpa perangkat keras NFC/biometrik, tersedia mode simulasi bawaan.

## Daftar isi

1. [Masalah](#masalah)
2. [Ringkasan](#ringkasan)
3. [Fitur](#fitur)
4. [Tangkapan layar dan desain Figma](#tangkapan-layar-dan-desain-figma)
5. [Deliverable dan dokumentasi](#deliverable-dan-dokumentasi)
6. [Alur demo](#alur-demo)
7. [Jalankan secara lokal](#jalankan-secara-lokal)
8. [Arsitektur](#arsitektur)
9. [Metode dan dasar keputusan](#metode-dan-dasar-keputusan)
10. [Validasi dan batasan](#validasi-dan-batasan)
11. [Pengujian](#pengujian)
12. [Struktur repositori](#struktur-repositori)
13. [Keselarasan rancangan dan implementasi](#keselarasan-rancangan-dan-implementasi)
14. [Alur kerja tim dan dokumentasi lain](#alur-kerja-tim-dan-dokumentasi-lain)
15. [Tim](#tim)
16. [Atribusi dan pustaka terbuka](#atribusi-dan-pustaka-terbuka)

## Masalah

Pelaporan barang hilang dan temuan di lingkungan kampus maupun area publik umumnya masih tersebar di grup pesan singkat, papan pengumuman, atau meja keamanan tanpa pencocokan terstruktur dan tanpa bukti kepemilikan yang kuat.

| Fokus | Mengapa proses konvensional lambat atau rawan keliru |
|---|---|
| Informasi tercecer | Laporan hilang dan temuan dikirim di banyak kanal terpisah sehingga pemilik dan penemu jarang saling menemukan secara cepat. |
| Pencocokan masih manual | Pengguna harus menggulir banyak unggahan satu per satu berdasarkan tebakan teks, tanpa analisis foto, warna dominan, atau kedekatan lokasi. |
| Titik lokasi kurang akurat | Keterangan lokasi berbasis teks bebas ("dekat kantin", "parkiran") sulit dipetakan untuk menyaring laporan yang relevan secara geografis. |
| Identifikasi barang pribadi lambat | Barang berharga seperti dompet, kunci, atau perangkat elektronik tidak memiliki pengenal digital cepat ketika ditemukan orang lain. |
| Risiko salah klaim | Penyerahan barang tanpa pertanyaan verifikasi rahasia dan konfirmasi identitas dua pihak rawan diklaim oleh orang yang bukan pemiliknya. |

## Ringkasan

ReFind menyatukan seluruh siklus *Lost &amp; Found* ke dalam satu aplikasi Android native (**Java + MVVM + Material 3**) dengan **4 sensor perangkat** (**GPS, kamera, NFC, fingerprint**):

| Modul | Peran utama | Teknologi / Sensor | Implementasi utama |
|---|---|---|---|
| **Pelaporan Lost &amp; Found** | Input laporan barang hilang/temuan beserta foto, warna, lokasi, dan pertanyaan verifikasi | Kamera (`TakePicture` + `FileProvider` + EXIF), Galeri, Firestore, Storage | `ReportFormActivity`, `PhotoPicker`, `ReportRepository` |
| **AI Matching Engine** | Mengekstrak label visual &amp; warna dominan dari foto lalu menghitung skor kemiripan otomatis | Google ML Kit Image Labeling (on-device) + `SimilarityScorer` | `ImageFeatureAnalyzer`, `SimilarityScorer`, `MatchRepository` |
| **Peta &amp; Lokasi** | Menentukan titik kejadian otomatis lewat GPS, menggeser pin manual, dan menampilkan peta temuan | `FusedLocationProviderClient` (GPS) + OpenStreetMap (`osmdroid`) | `LocationHelper`, `LocationPickerActivity`, `MapsFragment` |
| **Identifikasi NFC** | Mendaftarkan barang pribadi ke tag NFC (NDEF) dan memindai tag barang temuan secara instan | NFC (`Ndef` / `NdefFormatable`) + mode simulasi emulator | `NfcHelper`, `ItemFormActivity`, `NfcScanActivity` |
| **Notifikasi &amp; Pencarian** | Memberi tahu kandidat kecocokan secara realtime serta menyediakan filter &amp; pencarian cepat | Firestore `SnapshotListener`, debounce 300 ms, unread dot nav | `NotificationRepository`, `ReportsFragment`, `ReportViewModel` |
| **Klaim &amp; Serah Terima** | Memverifikasi kepemilikan lewat pertanyaan rahasia (maks. 3 kali) dan konfirmasi fingerprint dua pihak | `BiometricPrompt` (Fingerprint) + fallback konfirmasi demo | `BiometricHelper`, `ClaimActivity`, `ClaimRepository` |

## Fitur

| Fitur | Yang dikerjakan |
|---|---|
| Sistem desain Dark Magenta | Seluruh layar mengikuti [DESIGN.md](DESIGN.md): mode gelap murni (`#170E1A` / `#251829`), aksen magenta (`#F472B6`), font **Nunito** (`TextAppearance.ReFind.*`), tombol utama glossy (satu per layar), status chip *subtle bubble*, dan floating pill bottom nav dengan tombol **Scan** di tengah. |
| Beranda &amp; aksi cepat | `DashboardFragment`: grid aksi cepat 2×2 setinggi seragam (Lapor hilang, Lapor temuan, Barang saya, Peta temuan) dan daftar **Laporan aktif** yang menampilkan 5 laporan `ACTIVE`/`MATCHED` terbaru lengkap dengan badge jumlah total aktif. |
| Laporkan temuan dari kehilangan &amp; cabut laporan | Dari detail laporan hilang aktif, penemu bisa membuka form temuan dengan nama, kategori, dan warna terisi sebagai acuan; lokasi penemuan, deskripsi, foto, serta pertanyaan verifikasi tetap diisi penemu. Pelapor dapat mencabut laporan `ACTIVE`/`MATCHED`; status `CANCELLED` menyimpannya di Firestore namun mengeluarkannya dari feed aktif dan matching berikutnya. |
| Kamera &amp; pengunggahan foto | `PhotoPicker`: bottom sheet *Ambil foto* / *Pilih dari galeri*, izin runtime `CAMERA` (dengan fallback ke galeri jika ditolak), kompresi otomatis 1280 px + koreksi rotasi EXIF + JPEG 80%. Foto diunggah ke bucket publik Supabase; bila konfigurasi atau upload gagal, kegagalan tetap **non-fatal**, label ML Kit dihitung dari foto lokal, dan data laporan/barang tetap tersimpan di Firebase. |
| Pencarian &amp; filter laporan | `ReportsFragment`: pencarian client-side real-time (debounce 300 ms, case-insensitive, multi-kata) pada nama, kategori, warna, deskripsi, dan lokasi, tergabung dengan filter *Semua / Hilang / Temuan*, tetap bertahan saat rotasi layar, dan menyembunyikan nav pill ketika keyboard aktif. |
| AI Object Recognition &amp; Matching | Ekstraksi label objek on-device menggunakan ML Kit + warna dominan RGB, lalu dicocokkan terhadap hingga 20 laporan lawan jenis terbaru; skor `>= 0.55` otomatis membuat dokumen `matches` dan mengirim notifikasi ke kedua pihak. |
| Peta OpenStreetMap tanpa API key | `osmdroid` (`TileSourceFactory.MAPNIK`) dengan atribusi `CopyrightOverlay`, pin lokasi GPS default (fallback koordinat ITS jika izin ditolak), geser pin manual, marker laporan, serta tombol navigasi ke aplikasi peta. |
| Pendaftaran barang &amp; Scan NFC | Pemilik dapat mendaftarkan barang pribadi dan menulis ID ke tag NFC (NDEF). Penemu cukup memindai tag NFC untuk langsung mengidentifikasi pemilik dan memicu notifikasi klaim (tersedia tombol simulasi tulis/scan untuk emulator). |
| Klaim 3 percobaan &amp; Fingerprint | Pemilik menjawab pertanyaan verifikasi rahasia dari penemu (maksimal 3 percobaan) lalu verifikasi `BiometricPrompt`. Penemu mengonfirmasi serah terima dengan fingerprint hingga status laporan berubah menjadi `RETURNED`. |

## Tangkapan layar dan desain Figma

Referensi layar dari Figma (`docs/figma/`) yang menjadi acuan implementasi UI Dark Magenta di aplikasi:

**User Flow ReFind (4 alur utama &amp; 4 sensor).**

![User Flow ReFind: autentikasi NFC, pelaporan & AI matching, scan NFC, serta klaim biometrik](docs/figma/user-flow.png)

**Beranda dan daftar laporan aktif.**

<table>
  <tr>
    <td align="center" width="50%"><img src="docs/figma/dashboard.png" alt="Beranda ReFind dengan aksi cepat dan laporan aktif" width="280" /><br/><sub>Beranda: aksi cepat 2×2, laporan aktif, dan floating pill bottom nav + tombol Scan glossy</sub></td>
    <td align="center" width="50%"><img src="docs/figma/dashboard-kosong.png" alt="Beranda ReFind dalam kondisi kosong" width="280" /><br/><sub>Beranda (empty state): tampilan rapi ketika pengguna belum memiliki laporan aktif</sub></td>
  </tr>
</table>

**Form laporan hilang (terisi &amp; validasi error).**

<table>
  <tr>
    <td align="center" width="50%"><img src="docs/figma/form-laporan-hilang.png" alt="Form laporan hilang ReFind" width="280" /><br/><sub>Form laporan hilang: foto, detail barang, lokasi GPS, dan aksi simpan</sub></td>
    <td align="center" width="50%"><img src="docs/figma/form-laporan-hilang-error.png" alt="Form laporan hilang dengan state error" width="280" /><br/><sub>Validasi form: stroke merah <code>#EF4444</code> dan pesan error pada field wajib</sub></td>
  </tr>
</table>

**Detail kandidat kecocokan (dengan foto &amp; tanpa foto).**

<table>
  <tr>
    <td align="center" width="50%"><img src="docs/figma/detail-kandidat.png" alt="Detail kandidat kecocokan dengan foto" width="280" /><br/><sub>Detail kandidat: skor AI 87%, perbandingan foto, jarak 120 m, dan aksi klaim</sub></td>
    <td align="center" width="50%"><img src="docs/figma/detail-kandidat-tanpa-foto.png" alt="Detail kandidat tanpa foto" width="280" /><br/><sub>Detail kandidat (tanpa foto): skor turun ke 72% berbasis teks &amp; lokasi</sub></td>
  </tr>
</table>

**Alur penemu, sensor GPS, NFC, klaim, dan fingerprint (Prioritas 1).**

<table>
  <tr>
    <td align="center" width="33%"><img src="docs/figma/form-laporan-temuan.png" alt="Form laporan temuan dengan opsi NFC dan pertanyaan verifikasi" width="235" /><br/><sub>Form temuan: opsi NFC &amp; pertanyaan rahasia</sub></td>
    <td align="center" width="33%"><img src="docs/figma/pilih-lokasi.png" alt="Pilih lokasi OpenStreetMap dengan pin GPS" width="235" /><br/><sub>Pilih lokasi: peta gelap &amp; pin GPS ITS</sub></td>
    <td align="center" width="33%"><img src="docs/figma/scan-nfc.png" alt="Scan stiker NFC dengan radar pulse magenta" width="235" /><br/><sub>Scan NFC: pulse magenta &amp; mode simulasi</sub></td>
  </tr>
  <tr>
    <td align="center" width="33%"><img src="docs/figma/klaim-verifikasi.png" alt="Klaim dan pertanyaan verifikasi 3 percobaan" width="235" /><br/><sub>Klaim: pertanyaan rahasia (maks. 3 kali)</sub></td>
    <td align="center" width="33%"><img src="docs/figma/serah-terima-fingerprint.png" alt="Serah terima dengan BiometricPrompt dan status Returned" width="235" /><br/><sub>Serah terima: BiometricPrompt &amp; Returned</sub></td>
    <td align="center" width="33%"><img src="docs/figma/laporan-pencarian.png" alt="Daftar laporan dengan pencarian dan filter" width="235" /><br/><sub>Laporan: pencarian live &amp; filter jenis</sub></td>
  </tr>
</table>

**Autentikasi, barang NFC, notifikasi, dan profil (Prioritas 2–3).**

<table>
  <tr>
    <td align="center" width="33%"><img src="docs/figma/login.png" alt="Layar masuk ReFind" width="235" /><br/><sub>Login: autentikasi email &amp; kata sandi</sub></td>
    <td align="center" width="33%"><img src="docs/figma/register.png" alt="Layar buat akun ReFind" width="235" /><br/><sub>Register: pendaftaran akun baru</sub></td>
    <td align="center" width="33%"><img src="docs/figma/barang-saya-nfc.png" alt="Daftar barang pribadi dan status stiker NFC" width="235" /><br/><sub>Barang saya: kelola stiker NFC aktif</sub></td>
  </tr>
  <tr>
    <td align="center" width="50%"><img src="docs/figma/notifikasi.png" alt="Daftar notifikasi realtime dengan unread dot" width="235" /><br/><sub>Notifikasi: alert kecocokan &amp; scan NFC</sub></td>
    <td align="center" width="50%"><img src="docs/figma/profil.png" alt="Profil pengguna ReFind" width="235" /><br/><sub>Profil: ringkasan barang, laporan &amp; keluar</sub></td>
  </tr>
</table>

**Komponen mobile dan varian formulir responsif (`360dp`–`412dp`).**

<table>
  <tr>
    <td align="center" width="50%"><img src="docs/figma/komponen-mobile.png" alt="Komponen UI mobile ReFind" /><br/><sub>Komponen mobile: tombol glossy/sekunder, input, kartu, status chip, dan nav pill</sub></td>
    <td align="center" width="50%"><img src="docs/figma/varian-formulir-responsif.png" alt="Varian formulir responsif 360dp hingga 412dp" /><br/><sub>Adaptasi responsif formulir untuk lebar layar 360dp hingga 412dp</sub></td>
  </tr>
</table>

## Deliverable dan dokumentasi

Seluruh dokumen rancangan, spesifikasi UI, mockup interaktif, dan berkas siap unduh tersedia di repositori ini:

| Deliverable | Berkas / Tautan | Ringkasan |
|---|---|---|
| Rancangan Lengkap (PDF) | [exports/ReFind-Rancangan-FP-PEMMOB.pdf](exports/ReFind-Rancangan-FP-PEMMOB.pdf) | Dokumen gabungan 69 halaman: cover, 8 flow aplikasi, ERD &amp; arsitektur MVVM, rancangan UI/UX, serta lampiran diagram. |
| Rancangan Lengkap (DOCX) | [exports/ReFind-Rancangan-FP-PEMMOB.docx](exports/ReFind-Rancangan-FP-PEMMOB.docx) | Versi sumber Microsoft Word dari dokumen rancangan bagian 2. |
| Design System (Source of Truth) | [DESIGN.md](DESIGN.md) | Token warna Dark Magenta, tipografi Nunito, komponen, aturan copy Bahasa Indonesia, dan panduan state UI. |
| Flow Aplikasi | [docs/01-flow-aplikasi.md](docs/01-flow-aplikasi.md) | 8 diagram flowchart alur pengguna, sitemap layar, dan transisi status laporan/klaim. |
| Database &amp; Arsitektur | [docs/02-database-arsitektur.md](docs/02-database-arsitektur.md) | Skema 6 koleksi Firestore, ERD, arsitektur MVVM, security rules, dan pelacakan status issue. |
| Rancangan UI/UX | [docs/03-uiux-design.md](docs/03-uiux-design.md) | Prinsip desain, referensi ke `DESIGN.md`, wireframe seluruh layar, aksesibilitas, dan pemetaan XML. |
| Mockup Interaktif | [refind-pemmob.surge.sh](https://refind-pemmob.surge.sh) · [mockups/refind-mockup.html](mockups/refind-mockup.html) | Pratinjau interaktif layar aplikasi yang dapat dibuka langsung di browser maupun secara offline. |
| Panduan Kontribusi Tim | [CONTRIBUTING.md](CONTRIBUTING.md) | Aturan penamaan branch, Conventional Commits, alur Pull Request, dan checklist review. |

## Alur demo

**Tanpa instalasi (pratinjau daring):**
1. Buka **[Mockup Interaktif ReFind](https://refind-pemmob.surge.sh)** (atau file lokal [mockups/refind-mockup.html](mockups/refind-mockup.html)) untuk menjelajahi alur layar secara cepat di browser.
2. Buka **[Desain Figma ReFind](https://www.figma.com/design/Vr8qgNhJWNVxGWTsZJRZhg/ReFind---UI-Design)** atau folder [docs/figma/](docs/figma/) untuk melihat Global Style Matrix dan tampilan Dark Magenta final.

**Alur demo penuh di aplikasi Android (2 akun):**
1. **Register Akun A (Pemilik)** → masuk ke Beranda.
2. Buka **Barang Saya** → daftarkan barang pribadi → aktifkan NFC → tap tag fisik atau tekan **Simulasikan tulis tag**.
3. Kembali ke Beranda → **Lapor Hilang** → masukkan detail (mis. *Dompet kulit hitam*), ambil foto via kamera/galeri, pilih titik lokasi GPS → simpan.
4. Logout → **Register Akun B (Penemu)** → buka laporan kehilangan Akun A → tekan **Saya menemukan barang ini**. Nama, kategori, dan warna terisi sebagai acuan; lengkapi deskripsi, foto, lokasi penemuan, dan pertanyaan verifikasi (mis. *"Apa isi utama dompetnya?"*, jawaban *"KTP"*) → simpan.
5. **Akun A** menerima notifikasi kandidat match secara realtime → buka detail → tekan **Ini Barang Saya** → jawab pertanyaan verifikasi → konfirmasi **Fingerprint** → klaim berstatus `APPROVED`.
6. **Akun B** membuka detail laporan temuannya → **Konfirmasi Serah Terima** → verifikasi **Fingerprint** → status laporan otomatis berubah menjadi `RETURNED`.
7. Untuk membatalkan laporan milik sendiri yang masih aktif/ada kandidat, buka detailnya lalu tekan **Cabut laporan** dan konfirmasi. Statusnya disimpan sebagai `CANCELLED` dan tidak lagi muncul di feed aktif.
8. Uji juga tombol **Scan** (tengah bottom nav) untuk memindai tag NFC (fisik maupun simulasi) pada barang yang sudah terdaftar.

## Jalankan secara lokal

Prasyarat: **Android Studio** (dengan Android SDK API 37), **JDK 11+**, dan **Gradle Wrapper 9.6.0** (sudah tersedia di repo bersama AGP 9.4.1).

### 1. Buka project di Android Studio
1. Clone repositori lalu buka folder proyek di Android Studio.
2. Tunggu Gradle sync selesai (Android Studio akan membuat `local.properties` berisi `sdk.dir` otomatis).

### 2. Konfigurasi Firebase (wajib untuk pengujian data live)
1. Buka [Firebase Console](https://console.firebase.google.com) → **Add project** (mis. `refind-app`).
2. Tambahkan aplikasi Android dengan package name **`com.refind.app`**.
3. Unduh **`google-services.json`** lalu simpan di:
   ```text
   app/google-services.json
   ```
   *(Tidak di-commit ke git; lihat format contoh di [app/google-services.json.example](app/google-services.json.example).)*
4. **Authentication** → Sign-in method → aktifkan **Email/Password**.
5. **Cloud Firestore** → Create database → salin isi [firebase/firestore.rules](firebase/firestore.rules) ke tab **Rules** → Publish.
6. **Supabase Storage untuk foto**:
   - Isi `NEXT_PUBLIC_SUPABASE_URL` dan `NEXT_PUBLIC_SUPABASE_PUBLISHABLE_KEY` di `local.properties` pada root project. Nilai publishable key akan masuk ke APK dan memang ditujukan untuk aplikasi client; jangan pernah gunakan secret/service-role key.
   - Jalankan [supabase/storage-setup.sql](supabase/storage-setup.sql) di Supabase **SQL Editor** untuk membuat bucket publik `refind-photos` (maks. 10 MB, JPEG) dan policy upload.
   - Policy upload `anon` ini hanya untuk demo: pengguna publik dapat mencoba mengunggah foto. Jangan gunakan untuk produksi tanpa backend yang memverifikasi Firebase Auth. Jika upload gagal, proses laporan/barang tetap berjalan tanpa URL foto.

### 3. Peta OpenStreetMap (tanpa API key)
Peta menggunakan **osmdroid 6.1.20** dengan tile OpenStreetMap (`TileSourceFactory.MAPNIK`). Tidak memerlukan API key maupun billing account; aplikasi hanya butuh koneksi internet saat pertama kali memuat tile, dan atribusi `© OpenStreetMap contributors` tampil otomatis lewat `CopyrightOverlay`.

### 4. Build &amp; Run

```powershell
# Build APK debug
.\gradlew.bat :app:assembleDebug

# Jalankan unit test
.\gradlew.bat :app:testDebugUnitTest

# Install ke perangkat / emulator aktif
.\gradlew.bat :app:installDebug
```

Catatan perangkat:
- **ML Kit Image Labeling** mengunduh model secara otomatis saat pertama kali dipakai (memerlukan internet).
- **Kamera** mendukung foto langsung + galeri; jika izin kamera ditolak, aplikasi otomatis mengarahkan ke pemilihan galeri.
- **NFC** aktif penuh pada HP fisik berfitur NFC; di emulator gunakan tombol **Simulasikan scan** dan **Simulasikan tulis tag**.
- **Fingerprint** menggunakan `BiometricPrompt`; jika perangkat/emulator belum mendaftarkan sidik jari, tersedia dialog konfirmasi fallback untuk kebutuhan demo.

## Arsitektur

```mermaid
flowchart TB
    subgraph UI["UI Layer (Activity · Fragment · Adapter)"]
        U1[Splash · Login · Register]
        U2[MainActivity · Dashboard · Reports · Maps · Notifications · Profile]
        U3[ReportForm · ReportDetail · LocationPicker · Claim · Items · NfcScan]
    end

    subgraph VM["ViewModel Layer (LiveData)"]
        V1[AuthViewModel]
        V2[DashboardViewModel]
        V3[ReportViewModel]
        V4[ClaimViewModel]
    end

    subgraph REPO["Repository Layer"]
        R1[AuthRepository · ItemRepository]
        R2[ReportRepository · MatchRepository]
        R3[ClaimRepository · NotificationRepository]
    end

    subgraph SENSOR["Device · Sensor · AI Layer"]
        S1[PhotoPicker<br/>Kamera + EXIF]
        S2[LocationHelper<br/>GPS + osmdroid]
        S3[NfcHelper<br/>NDEF Read/Write]
        S4[BiometricHelper<br/>Fingerprint]
        S5[ImageFeatureAnalyzer<br/>ML Kit + Dominant Color]
        S6[SimilarityScorer<br/>Weighted Matching]
    end

    subgraph CLOUD["Firebase + Supabase"]
        F1[(Firebase Auth)]
        F2[(Cloud Firestore<br/>6 Koleksi)]
        F3[(Supabase Storage<br/>Foto, upload non-fatal)]
    end

    U1 --> V1 --> R1 --> F1
    U2 --> V2 --> R2
    U2 --> V3 --> R2
    U3 --> V3
    U3 --> V4 --> R3
    R1 --> F2
    R2 --> F2
    R3 --> F2
    R1 --> F3
    R2 --> F3
    U3 --> S1
    U2 --> S2
    U3 --> S2
    U3 --> S3
    U3 --> S4
    U3 --> S5
    R2 --> S6
```

| Lapis | Lokasi | Tanggung jawab |
|---|---|---|
| **UI Layer** | `app/src/main/java/com/refind/app/ui/` &amp; `res/` | Render state Material 3 (ViewBinding), input pengguna, navigasi floating pill, dan interaksi sensor di layar. |
| **ViewModel Layer** | `ui/{auth,dashboard,report,claim}/*ViewModel.java` | Menyimpan state layar (`LiveData`), state pencarian/filter laporan, dan memanggil repository tanpa menyentuh Firestore langsung. |
| **Repository Layer** | `data/repository/` (`Auth`, `Item`, `Report`, `Match`, `Claim`, `Notification`) | Satu-satunya pintu akses ke Firebase Auth/Firestore untuk akun dan data aplikasi, serta Supabase Storage untuk foto melalui callback terstruktur (`RepositoryCallback<T>`). |
| **AI &amp; Sensor Layer** | `ml/`, `sensor/`, `util/PhotoPicker.java` | Analisis gambar ML Kit + ekstraksi warna dominan, perhitungan skor kemiripan, GPS/osmdroid, NFC NDEF, BiometricPrompt, dan kamera + EXIF. |
| **Backend rules** | `firebase/firestore.rules`, `supabase/storage-setup.sql` | Rules Firestore membatasi akses data; policy Supabase membatasi upload foto pada bucket dan jalur objek yang disediakan (role `anon`, demo only). |

## Metode dan dasar keputusan

| Komponen | Metode / Rumus | Acuan Implementasi |
|---|---|---|
| Skor kemiripan AI Matching | `score = 0.30·label_ML + 0.25·teks + 0.20·kategori + 0.15·warna + 0.10·lokasi` (filter label generik & warna di stopwords + cap `0.45` saat nama barang konflik); ambang kandidat cocok `>= 0.55` dari maks. 20 laporan lawan jenis terbaru. | [SimilarityScorer.java](app/src/main/java/com/refind/app/ml/SimilarityScorer.java) |
| Kemiripan warna | Jarak Euclidean RGB ternormalisasi (`1 - dist / 441.6729`) dari warna dominan foto (`dominantColorHex`) atau peta warna teks Indonesia (17 warna). | `SimilarityScorer.colorSimilarity` |
| Kemiripan label ML &amp; teks | Indeks Jaccard (`\|A ∩ B\| / \|A ∪ B\|`) pada label on-device ML Kit serta token kata kunci nama + deskripsi (dengan penyaringan *stopwords* ID/EN). | `SimilarityScorer.labelSimilarity`, `textSimilarity` |
| Kedekatan geografis | Jarak Haversine (km): `<= 1 km` bernilai `1.0`, `>= 5 km` bernilai `0.0`, interpolasi linear `(5 - km) / 4` di antaranya. | `SimilarityScorer.haversineKm` |
| Verifikasi klaim dua lapis | Jawaban pertanyaan rahasia dibatasi maksimal **3 percobaan** sebelum ditolak otomatis, dilanjutkan verifikasi `BiometricPrompt` dari pemilik dan penemu. | `ClaimRepository`, `BiometricHelper` |
| Query tanpa composite index | Daftar "Laporan aktif" di Beranda dan pencarian di halaman Laporan difilter serta diurutkan di sisi klien agar tidak memerlukan konfigurasi composite index Firestore pada skala demo. | `ReportRepository.listenMyActiveReports`, `ReportViewModel` |
| Ketahanan unggah foto | Foto di-resize ke maks. 1280 px (JPEG 80%, rotasi EXIF), timeout koneksi Supabase 15 detik, dan error upload ditandai `@Exclude` lokal (`photoUploadFailed`) agar laporan/barang tetap tersimpan. | `PhotoPicker`, `StorageUtils`, `Report.java` |

## Validasi dan batasan

- **Matching dijalankan di sisi klien.** Pencocokan otomatis mengevaluasi maksimal 20 laporan lawan jenis terbaru tanpa Cloud Functions; cukup responsif untuk skala demo, namun untuk produksi sebaiknya dipindah ke backend.
- **Keamanan `verificationAnswer` bersifat demo-grade.** Jawaban verifikasi masih tersimpan pada dokumen `reports` dan secara teknis dapat dibaca klien lain; untuk rilis produksi validasi jawaban wajib dipindah ke Cloud Functions / server tepercaya, dan [firebase/firestore.rules](firebase/firestore.rules) perlu diperketat per field.
- **Upload Supabase memakai policy `anon` untuk demo.** Publishable key memang boleh berada di client, tetapi siapa pun dapat mencoba mengunggah ke bucket publik. Untuk produksi, pindahkan upload ke backend yang memverifikasi Firebase Auth; jangan pernah memasukkan Supabase secret/service-role key ke APK.
- **Notifikasi realtime in-app (tanpa FCM push).** Notifikasi berjalan realtime selama aplikasi aktif menggunakan Firestore `SnapshotListener`; push notification background (FCM) dicatat sebagai pengembangan lanjutan (#24).
- **Keterbatasan fitur visual tertentu terhadap Figma.** Sebagian elemen lanjutan (chip kategori &amp; prompt NFC di form #17, reverse geocoding alamat #23, serta beberapa state lanjutan Scan NFC/Claim) sedang dalam penyempurnaan di GitHub Issues.

## Pengujian

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
```

Verifikasi terbaru pada branch `main`:
- **Build**: `:app:assembleDebug` **BUILD SUCCESSFUL** (Gradle 9.6.0, AGP 9.4.1, compileSdk 37, Java 11).
- **Unit Test (14 kasus uji lulus)**:
  - [ReportSearchFilterTest.java](app/src/test/java/com/refind/app/ui/report/ReportSearchFilterTest.java) (6 uji): query kosong/blank, sumber `null`, pencocokan case-insensitive nama &amp; deskripsi, pencocokan kategori/warna/lokasi, pencocokan multi-kata dengan spasi ekstra, serta normalisasi whitespace.
  - [SimilarityScorerTest.java](app/src/test/java/com/refind/app/ml/SimilarityScorerTest.java) (7 uji): skor tinggi &amp; chip alasan otomatis, barang tidak cocok di bawah threshold, skor tanpa foto lebih rendah dari skor dengan foto, simetri urutan argumen, alias warna Indonesia, format jarak meter/km, serta keamanan terhadap `null`.
- **Uji Perangkat Fisik (PR #27)**: grid aksi cepat Dashboard pada lebar `360dp`, `412dp`, dan skala font `1.3×`, pengambilan foto kamera + fallback izin ditolak ke galeri, filter 5 laporan aktif terbaru (status `RETURNED` tersaring), serta pencarian laporan kombinasi filter *Hilang/Temuan*.

## Struktur repositori

```text
FP-PEMMOB/
├── README.md · CONTRIBUTING.md · DESIGN.md · AGENTS.md · CLAUDE.md
├── docs/
│   ├── 01-flow-aplikasi.md          # 8 flowchart + sitemap + state laporan/klaim
│   ├── 02-database-arsitektur.md    # 6 koleksi Firestore, ERD, arsitektur MVVM, status issue
│   ├── 03-uiux-design.md            # prinsip desain, rujukan DESIGN.md, wireframe layar
│   └── figma/                       # logo SVG (refind-logo.svg) + 21 referensi PNG (termasuk User Flow)
├── exports/
│   ├── ReFind-Rancangan-FP-PEMMOB.pdf   # dokumen rancangan gabungan (69 halaman)
│   └── ReFind-Rancangan-FP-PEMMOB.docx  # sumber Word rancangan gabungan
├── mockups/
│   ├── refind-mockup.html           # mockup interaktif Dark Magenta (offline & Surge)
│   └── deploy-surge.ps1             # skrip deploy ke https://refind-pemmob.surge.sh
├── firebase/
│   ├── firestore.rules              # aturan akses 6 koleksi Firestore
│   └── storage.rules                # aturan akses unggah foto Storage
├── gradle/, gradlew, gradlew.bat, build.gradle, settings.gradle
└── app/
    ├── google-services.json.example # contoh konfigurasi Firebase (file asli di-gitignore)
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml  # izin GPS, Kamera, NFC, Biometric + FileProvider
        │   ├── java/com/refind/app/
        │   │   ├── data/model/      # User, Item, Report, MatchCandidate, Claim, AppNotification
        │   │   ├── data/repository/ # Auth, Item, Report, Match, Claim, Notification Repository
        │   │   ├── ml/              # ImageFeatureAnalyzer, SimilarityScorer (+ MatchAnalysis)
        │   │   ├── sensor/          # LocationHelper, NfcHelper, BiometricHelper
        │   │   ├── ui/              # Splash, Main, auth, dashboard, report, maps, notification, profile, item, nfc, claim, common
        │   │   └── util/            # Constants, DateUtils, FirebaseConfig, PhotoPicker, RepositoryCallback, StorageUtils
        │   └── res/                 # layout, drawable, font (Nunito), color, animator, menu, values, xml
        └── test/java/com/refind/app/
            ├── ml/SimilarityScorerTest.java
            └── ui/report/ReportSearchFilterTest.java
```

## Keselarasan rancangan dan implementasi

Ringkasan perbandingan antara rancangan bagian 2 ([docs/](docs/)) dan kondisi kode saat ini (pelacakan penuh di [Issue #14](https://github.com/oooryzaaa/FP_PEMMOB_REFIND/issues/14)):

| Komponen Rancangan | Implementasi Saat Ini | Status |
|---|---|---|
| Flow, ERD, MVVM, &amp; Design System | `docs/01–03`, `DESIGN.md`, `docs/figma/` (20 PNG), `exports/` | Selesai (#1–#11, #13; PR #31) |
| UI Dark Magenta + Nunito + Nav Pill | Seluruh layout XML, token warna, tipografi, komponen | Selesai (PR #27) |
| Mockup Interaktif Dark Magenta | `mockups/refind-mockup.html` (18 layar, live di Surge) | Selesai (PR #29) |
| AI Matching + Skor % &amp; Chip Alasan | `ImageFeatureAnalyzer`, `SimilarityScorer`, `MatchRepository`, `ReportDetailActivity` + 7 unit test | Selesai (#18; PR #30) |
| Form Lost/Found + Kamera + Search | `ReportFormActivity`, `PhotoPicker`, `ReportsFragment` + 6 unit test | Penyempurnaan chip/NFC (#17, #22) |
| GPS &amp; OpenStreetMap (`osmdroid`) | `LocationHelper`, `LocationPickerActivity`, `MapsFragment` | Kode selesai; reverse geocode lanjut di #23 |
| NFC &amp; Klaim Fingerprint | `NfcHelper`, `BiometricHelper`, `ClaimActivity` + simulasi | Kode selesai; QA HP fisik lanjut di #19, #20 |
| Setup Firebase &amp; Security Rules | `firebase/*.rules`, `google-services.json.example` | Dikerjakan (#15, #21) |
| Notifikasi Realtime | Firestore listener in-app + unread dot di bottom nav | In-app selesai; FCM opsional (#24) |
| QA End-to-End &amp; Laporan Akhir | `assembleDebug` &amp; 13 unit test hijau | Persiapan demo &amp; laporan (#25, #26) |

## Alur kerja tim dan dokumentasi lain

Seluruh pengembangan menggunakan alur **Issue → Branch → Pull Request → Review → Merge** agar branch `main` selalu stabil:
- Daftar penugasan: [GitHub Issues](https://github.com/oooryzaaa/FP_PEMMOB_REFIND/issues) (filter label `figma` / `aplikasi`)
- Tracking keseluruhan: [Issue #14 — Daftar penugasan FP PEMMOB](https://github.com/oooryzaaa/FP_PEMMOB_REFIND/issues/14)
- Dokumen pendukung: [CONTRIBUTING.md](CONTRIBUTING.md) · [DESIGN.md](DESIGN.md) · [AGENTS.md](AGENTS.md) · [CLAUDE.md](CLAUDE.md)

## Tim

Departemen Teknologi Informasi, Fakultas Teknologi Elektro dan Informatika Cerdas (FTEIC), Institut Teknologi Sepuluh Nopember (ITS), Surabaya:

- **Oryza Qiara Ramadhani** (`5027241084`)
- **Erlinda Annisa** (`5027241108`)
- **M Alfaeran Auriga Ruswandi** (`5027241115`)

## Atribusi dan pustaka terbuka

Peta menggunakan **OpenStreetMap** melalui pustaka [osmdroid](https://github.com/osmdroid/osmdroid) (`© OpenStreetMap contributors`). Analisis objek on-device menggunakan **Google ML Kit Image Labeling**. Backend menggunakan **Firebase Android SDK** (Auth, Firestore) dan **Supabase Storage** untuk foto. Antarmuka dibangun dengan **Material Components for Android**, **Glide**, **AndroidX Biometric &amp; ExifInterface**, serta tipografi **Nunito** (Google Fonts, SIL OFL).
