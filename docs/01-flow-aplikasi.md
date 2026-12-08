# ReFind — Flow Aplikasi

Dokumen ini adalah rancangan flow aplikasi ReFind (AI-Powered Lost & Found) untuk FP PEMMOB.
Sumber flow: `FP PEMMOB.drawio` (8 diagram) yang sudah dirapikan dan dilengkapi detail teknis
(Firebase, ML Kit, 4 sensor **GPS/Kamera/NFC/Fingerprint**). Versi visual juga tersedia di
halaman **`User Flow`** pada file Figma `ReFind - UI Design` (`docs/figma/user-flow.png`).

## 1. Aktor dan Peran

| Aktor | Peran |
|---|---|
| **Pemilik Barang** | Mendaftarkan barang + NFC tag, melaporkan barang hilang, menerima notifikasi, mengajukan klaim, verifikasi fingerprint saat menerima barang. |
| **Penemu** | Menemukan barang, scan NFC tag atau membuat laporan temuan, menjawab klaim dengan pertanyaan verifikasi rahasia, konfirmasi serah terima dengan fingerprint. |
| **Sistem** | AI Object Recognition (ML Kit), Matching Engine (skor kemiripan), Notifikasi realtime, validasi klaim. |

Satu akun bisa berperan sebagai pemilik maupun penemu pada waktu yang berbeda.

## 2. Peta Layar (Sitemap)

```mermaid
flowchart LR
    S([Splash]) --> C{Sudah login?}
    C -->|Belum| L[Login]
    L --> R[Register]
    L --> H[Home / Dashboard]
    R --> L

    H --> M[Laporan]
    H --> P[Peta]
    H --> N[Notifikasi]
    H --> PR[Profil]
    H --> RF[Form Lapor<br/>Lost / Found]
    H --> IT[Daftar Barang Saya]
    H --> NS[Scan NFC]

    RF --> LP[Pilih Lokasi<br/>di Peta]
    RF --> RD[Detail Laporan]
    M --> RD
    P --> RD
    N --> RD
    RD --> CL[Klaim & Verifikasi]
    CL --> FP[Konfirmasi<br/>Fingerprint]
    FP --> DONE[Status Returned]

    IT --> IF[Form Barang + NFC]
    NS --> RD
    NS --> RF
    PR --> OUT[Logout]
    OUT --> L
    RD -->|Laporan hilang aktif| RF
    RD -->|Laporan sendiri aktif / ada kandidat| WD[Cabut laporan]
```

## 3. Flow Utama

### 3.1 Flow A — Overall / Navigasi Utama

```mermaid
flowchart TD
    A([Start]) --> B[Open ReFind]
    B --> C{Sudah memiliki akun?}
    C -->|Belum| D[Register]
    D --> E[Input Data Pengguna]
    E --> F[Simpan Data ke Firebase]
    F --> G[Login]
    C -->|Sudah| G
    G --> H[Validasi Akun]
    H --> I{Login Berhasil?}
    I -->|Tidak| G
    I -->|Ya| J[Dashboard]
    J --> K{Pilih Aktivitas}
    K -->|Registrasi Barang| L[Daftarkan Barang]
    L --> M{Menggunakan NFC?}
    M -->|Ya| N[Tulis ID dan Link ReFind ke NFC Tag]
    M -->|Tidak| O[Simpan Data Barang]
    N --> O
    O --> J
    K -->|Scan NFC Barang Temuan| P[Penemu Scan NFC Tag]
    P --> Q[Identifikasi ID Barang]
    Q --> R{ID Terdaftar?}
    R -->|Tidak| U[Isi Laporan Penemuan]
    R -->|Ya| S[Notifikasi ke Pemilik dan Penemu]
    K -->|Lost Item| T[Isi Laporan Kehilangan]
    K -->|Found Item| U
    T --> V[Isi Deskripsi dan Foto jika Ada]
    U --> V
    V --> W[Pin Lokasi Default dari GPS]
    W --> X{Lokasi Pin Sesuai?}
    X -->|Tidak| Y[Geser Pin Manual]
    X -->|Ya| Z[Simpan Laporan ke Firestore]
    Y --> Z
    Z --> AA[AI Object Recognition dan Matching]
    AA --> AB{Ada Kandidat Cocok?}
    AB -->|Tidak| AC[Laporan Tetap Aktif untuk Matching Berikutnya]
    AC --> J
    AB -->|Ya| S
    S --> AD[Pemilik Lihat Detail dan Lokasi di Peta]
    AD --> AE[Pemilik Ajukan Klaim]
    AE --> AF[Pemilik Jawab Pertanyaan Verifikasi]
    AF --> AG{Jawaban Sesuai?}
    AG -->|Tidak| AH{Percobaan Kurang dari 3?}
    AH -->|Ya| AF
    AH -->|Tidak| AI[Klaim Ditolak]
    AG -->|Ya| AJ[Koordinasi dan Bertemu]
    AJ --> AK[Konfirmasi Serah Terima dengan Fingerprint]
    AK --> AL[Update Status: Returned]
    K -->|Logout| AM([End])
    AI --> AM
    AL --> AM
```

### 3.2 Flow B — Register & Login

```mermaid
flowchart TD
    A([Start]) --> B[Open ReFind]
    B --> C{Sudah Memiliki Akun?}
    C -->|Belum| D[Pilih Register]
    D --> E[Isi Nama, Email, Password]
    E --> F{Data Valid?}
    F -->|Tidak| E
    F -->|Ya| G[Simpan Data Pengguna]
    G --> H[Akun Berhasil Dibuat]
    H --> I[Login]
    C -->|Sudah| I
    I --> J[Masukkan Email dan Password]
    J --> K[Validasi Data Login]
    K --> L{Login Berhasil?}
    L -->|Tidak| M[Tampilkan Pesan Kesalahan]
    M --> I
    L -->|Ya| N[Masuk ke Dashboard]
    N --> O([End])
```

| Validasi | Aturan |
|---|---|
| Nama | Wajib, minimal 3 karakter |
| Email | Wajib, format email valid |
| Password | Wajib, minimal 6 karakter, tidak ditampilkan (PasswordToggle) |
| Gagal login | Pesan dari FirebaseAuth (mis. email/password salah) ditampilkan via Snackbar |

### 3.3 Flow C — Lost & Found Reporting

```mermaid
flowchart TD
    A([Start]) --> B[Dashboard]
    B --> C[Pilih Reporting]
    C --> D{Jenis Laporan?}
    D -->|Lost Item| E[Form Kehilangan]
    D -->|Found Item| F{Barang Punya NFC Tag?}
    F -->|Ya| G[Lanjut ke Alur NFC Item Identification]
    F -->|Tidak| H[Form Penemuan]
    E --> I[Input Nama Barang]
    H --> I
    I --> J[Ambil atau Upload Foto, Opsional untuk Lost]
    J --> K[Input Kategori, Warna, Deskripsi]
    K --> L[Input Waktu Kejadian]
    L --> M[Pin Lokasi Default dari GPS]
    M --> N{Lokasi Pin Sesuai?}
    N -->|Tidak| O[Geser Pin Manual]
    N -->|Ya| P{Data Wajib Lengkap?}
    O --> P
    P -->|Tidak| Q[Lengkapi Field yang Kurang]
    Q --> P
    P -->|Ya| R[Simpan Laporan ke Firestore]
    R --> S[Kirim ke AI Matching]
    S --> T[Tampilkan Detail Laporan]
    T --> Z([End])
    G --> Z
```

Catatan implementasi:
- `Lost Item` dan `Found Item` memakai **satu form activity** (`ReportFormActivity`) dengan extra `type`.
- Pengambilan foto memakai `PhotoPicker` (**Kamera + Galeri** dengan izin runtime `CAMERA`, fallback
  galeri jika ditolak, auto-resize 1280 px + rotasi EXIF). Foto diunggah ke Supabase Storage
  (`refind-photos/reports/{uid}/{timestamp}.jpg`) lalu URL publiknya disimpan di Firestore. Jika
  Supabase belum dikonfigurasi atau gagal, unggah foto bersifat **non-fatal** (timeout 15 detik):
  label ML Kit tetap diekstrak dari foto lokal dan laporan tetap tersimpan tanpa `photoUrl`.
- Kategori memakai **chip tunggal** (`ChipGroup`, 6 kategori sesuai Figma: Dompet, Kunci, Elektronik,
  Tas, Botol, Lainnya).
- Field **Nama tempat (`address`)** diisi otomatis via reverse geocode (`Geocoder` di background thread)
  saat pin berubah dan tetap dapat disunting manual pengguna untuk pencarian lokasi.
- Untuk `FOUND`, tersedia pertanyaan **"Barang punya stiker NFC?"** (dapat langsung memindai tag via
  `NfcScanActivity` mode `EXTRA_NFC_SCAN_ONLY`), serta field wajib **pertanyaan verifikasi** +
  **jawaban rahasia** (dipakai saat klaim).
- Setelah simpan, matching dijalankan otomatis (Flow D).

### 3.4 Flow D — AI Object Recognition & Matching

```mermaid
flowchart TD
    A([Start]) --> B[Laporan Lost atau Found Masuk]
    B --> C{Laporan Memiliki Foto?}
    C -->|Ya| D[Ambil Foto dari Laporan]
    D --> E[Preprocessing Gambar]
    E --> F[ML Kit Image Labeling]
    F --> G[Ekstrak Fitur Visual: Label, Warna Dominan]
    C -->|Tidak| I[Gunakan Data Teks: Kategori, Warna, Deskripsi]
    G --> H[Simpan Hasil Analisis ke Laporan]
    I --> H
    H --> J[Ambil Laporan Aktif dengan Jenis Berlawanan]
    J --> K[Bandingkan Fitur Visual dan Teks]
    K --> L[Bandingkan Lokasi: radius longgar untuk Lost]
    L --> M[Hitung Skor Kemiripan 0..1]
    M --> N{Skor ≥ 0.55?}
    N -->|Tidak| O[Laporan Tetap Aktif untuk Matching Berikutnya]
    N -->|Ya| Q[Simpan Kandidat Matching]
    Q --> R[Kirim ke Smart Matching Notification]
    O --> P([End])
    R --> P
```

Rumus skor kemiripan (bobot total 1.0):

| Komponen | Bobot | Cara ukur |
|---|---|---|
| Kategori | 0.30 | Sama persis = 1.0; substring = 0.5 |
| Warna dominan | 0.20 | Jarak RGB ternormalisasi |
| Label ML Kit | 0.25 | Jaccard overlap label (top 5) |
| Kemiripan teks | 0.15 | Jaccard kata pada nama + deskripsi |
| Jarak lokasi | 0.10 | ≤1 km = 1.0, turun linear sampai 5 km |

Ambang kandidat: **0.55**. Kandidat terbaik disimpan sebagai `matches/{matchId}`.

> Matching dijalankan di klien pembuat laporan (tanpa Cloud Functions). Lihat `docs/02` bagian
> Arsitektur untuk alasan dan batasannya.

### 3.5 Flow E — GPS & OpenStreetMap (osmdroid)

```mermaid
flowchart TD
    A([Start]) --> B[Pengguna Membuat Laporan]
    B --> C[Request Izin Lokasi]
    C --> D{Izin Diberikan?}
    D -->|Tidak| E[Pin Default di Titik Tengah Kampus ITS]
    D -->|Ya| F[Aktifkan GPS]
    F --> G[Ambil Latitude dan Longitude]
    G --> H{Lokasi Berhasil Didapat?}
    H -->|Tidak| E
    H -->|Ya| I[Pin Default di Lokasi Pelapor]
    E --> J{Jenis Laporan?}
    I --> J
    J -->|Lost| K[Tanya: Apakah Barang Hilang di Lokasi Ini?]
    J -->|Found| L{Lokasi Pin Sudah Sesuai?}
    K --> L
    L -->|Tidak| M[Geser Pin Manual di Peta]
    L -->|Ya| N[Simpan Koordinat]
    M --> N
    N --> O[Tampilkan Lokasi pada Peta OSM]
    O --> P[Pengguna Melihat Peta]
    P --> Q{Ingin Navigasi?}
    Q -->|Ya| R[Buka Navigasi Eksternal]
    Q -->|Tidak| S([End])
    R --> S
```

Titik default kampus: `-7.2819, 112.7951` (ITS Sukolilo).
Layar terkait: `LocationPickerActivity` (geser pin), `MapsFragment` (semua laporan),
`ReportDetailActivity` (peta kecil + tombol navigasi).

### 3.6 Flow F — NFC Item Identification

```mermaid
flowchart TD
    A([Start]) --> B[Pemilik Mendaftarkan Barang]
    B --> C[Input Data Barang]
    C --> D{HP Mendukung NFC?}
    D -->|Tidak| E[Simpan Barang tanpa NFC]
    D -->|Ya| F[Tulis ID Unik dan Link ReFind ke NFC Tag]
    F --> G[Simpan ID NFC ke Firestore]
    G --> H[Barang Siap Digunakan]
    H --> I[Barang Ditemukan]
    I --> J[Penemu Scan NFC dengan Smartphone]
    J --> K{Tag Terbaca?}
    K -->|Tidak| L{Percobaan Kurang dari 3?}
    L -->|Ya| J
    L -->|Tidak| M[Buat Laporan Found Manual]
    K -->|Ya| N{Aplikasi ReFind Terinstal?}
    N -->|Tidak| O[Link Membuka Halaman Web ReFind]
    N -->|Ya| P[Buka Aplikasi ReFind]
    O --> Q[Baca ID Unik NFC]
    P --> Q
    Q --> R[Cari ID pada Firestore]
    R --> S{ID Terdaftar?}
    S -->|Tidak| M
    S -->|Ya| T[Ambil Data Pemilik]
    T --> U[Kirim Notifikasi ke Pemilik dan Penemu]
    U --> V[Lanjut ke Item Claim]
    E --> Z([End])
    M --> Z
    V --> Z
```

Detail teknis:
- Payload NDEF: URI `https://refind.app/i/{itemId}` (fallback universal link) + teks `ReFind:{itemId}`.
- Scan dibaca via `NfcAdapter` foreground dispatch di `NfcScanActivity` (`Ndef` / `NdefFormatable`).
- Jika tag belum terdaftar → arahkan ke form Found dengan `nfcTagId` terisi.
- Untuk demo tanpa stiker NFC fisik, sediakan mode "Simulasikan scan" di layar NFC.

### 3.7 Flow G — Smart Matching Notification

```mermaid
flowchart TD
    A([Start]) --> B[Terima Kandidat Matching dari AI atau NFC]
    B --> C[Ambil Data Pemilik dan Penemu]
    C --> D[Buat Notifikasi]
    D --> E[Kirim Notifikasi ke Pemilik dan Penemu]
    E --> F[Pemilik Membuka Notifikasi]
    F --> G[Lihat Detail Barang Temuan]
    G --> H[Lihat Lokasi Penemuan]
    H --> I{Barang Ini Milik Saya?}
    I -->|Ya| J[Masuk ke Item Claim]
    I -->|Tidak| K[Tandai Bukan Milik Saya]
    K --> L[Kandidat Dihapus dari Daftar Matching]
    J --> M([End])
    L --> M
```

Implementasi notifikasi & detail kandidat:
- Dokumen `notifications/{id}` ditulis saat match dibuat; diterima lawan secara **realtime** lewat
  Firestore snapshot listener (indikator *unread dot* di bottom nav).
- Pada `ReportDetailActivity`, kartu kecocokan menampilkan **skor `%` AI asli**, **chip alasan
  kecocokan** (`SimilarityScorer.MatchAnalysis`), baris laporan kandidat lawan + tombol buka, pin
  kedua di peta, serta tombol **Bukan milikku** yang menandai dokumen match menjadi `REJECTED`.
- FCM push notification disiapkan sebagai enhancement (butuh kredensial server); untuk demo
  notifikasi in-app sudah cukup.

### 3.8 Flow H — Item Claim & Fingerprint Verification

```mermaid
flowchart TD
    A([Start]) --> B[Pemilik Menerima Notifikasi]
    B --> C[Pemilik Mengajukan Klaim]
    C --> D[Sistem Tampilkan Pertanyaan Verifikasi dari Penemu]
    D --> E[Pemilik Menjawab Detail Tersembunyi Barang]
    E --> F{Jawaban Sesuai Menurut Penemu?}
    F -->|Tidak| G{Percobaan Kurang dari 3?}
    G -->|Ya| E
    G -->|Tidak| H[Klaim Ditolak]
    F -->|Ya| I[Penemu dan Pemilik Koordinasi via Chat]
    I --> J[Bertemu untuk Serah Terima]
    J --> K[Penemu Cek Barang dan Status Klaim]
    K --> L{Barang Sesuai Klaim?}
    L -->|Tidak| M[Batalkan Serah Terima]
    L -->|Ya| N[Konfirmasi dengan Fingerprint]
    N --> O{Fingerprint Berhasil?}
    O -->|Tidak| P[Gunakan Cadangan PIN atau Pola HP]
    O -->|Ya| Q[Pemilik Konfirmasi Terima dengan Fingerprint atau PIN]
    P --> Q
    Q --> R[Update Status Barang: Returned]
    H --> Z([End])
    M --> Z
    R --> Z
```

Catatan implementasi:
- Fingerprint memakai `BiometricPrompt` (androidx.biometric) — tidak menyimpan sidik jari,
  hanya memverifikasi bahwa device owner membuka aplikasi.
- Percobaan jawaban maksimal **3**; setelah itu klaim `REJECTED` dan pemilik bisa klaim ulang
  setelah 24 jam (opsional).
- Chat penuh di luar scope; untuk demo koordinasi lewat WhatsApp / kontak yang ditampilkan.

## 4. Navigasi Teknis (Activity/Fragment)

| Layar | Implementasi | Data masuk |
|---|---|---|
| Splash | `SplashActivity` | — |
| Login / Register | `LoginActivity`, `RegisterActivity` | — |
| Dashboard | `MainActivity` + `DashboardFragment` | uid sesi |
| Feed laporan | `ReportsFragment` | filter `type` + pencarian teks (`search`) |
| Peta | `MapsFragment` | laporan `ACTIVE` (dibuka dari tile Dashboard) |
| Notifikasi | `NotificationsFragment` | uid |
| Profil | `ProfileFragment` | uid |
| Barang saya | `ItemsActivity` | uid |
| Form barang | `ItemFormActivity` | `itemId` (opsional) |
| Form laporan | `ReportFormActivity` | `type` (LOST/FOUND), prefill + `sourceLostReportId` dari laporan hilang (opsional), `nfcTagId`, `address` |
| Pilih lokasi | `LocationPickerActivity` | lat/lng awal |
| Detail laporan | `ReportDetailActivity` | `reportId` (+ match score `%`, chip alasan, counterpart); laporan hilang aktif milik orang lain dapat dibalas lewat form temuan dengan prefill |
| Scan NFC | `NfcScanActivity` | `EXTRA_NFC_SCAN_ONLY` (opsional, dari form temuan) |
| Klaim & verifikasi | `ClaimActivity` | `reportId`, `matchId` |

## 5. Status dan Transisi Data

```mermaid
stateDiagram-v2
    [*] --> ACTIVE : laporan dibuat
    ACTIVE --> MATCHED : kandidat match ditemukan
    MATCHED --> CLAIMED : klaim disetujui
    CLAIMED --> RETURNED : fingerprint serah terima sukses
    ACTIVE --> CANCELLED : pelapor mencabut laporan
    MATCHED --> CANCELLED : pelapor mencabut laporan
    ACTIVE --> EXPIRED : 30 hari tanpa hasil
    MATCHED --> ACTIVE : semua kandidat ditolak
    RETURNED --> [*]
```

| Entity | Status |
|---|---|
| Report | `ACTIVE`, `MATCHED`, `CLAIMED`, `RETURNED`, `EXPIRED`, `CANCELLED` |
| Match | `NEW`, `ACCEPTED`, `REJECTED` |
| Claim | `PENDING`, `APPROVED`, `REJECTED`, `COMPLETED` |
| Notification | — (punya flag `read`) |
