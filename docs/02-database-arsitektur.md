# ReFind — Struktur Database & Arsitektur Aplikasi

Stack: **Android native Java** + **Firebase** (Auth, Firestore) + **Supabase Storage** (foto) + **ML Kit** (image
labeling on-device) + sensor **GPS, kamera, NFC, fingerprint** + **osmdroid (OpenStreetMap)**.

## 1. Arsitektur Aplikasi

```mermaid
flowchart TB
    subgraph UI["UI Layer (Activity / Fragment / Adapter)"]
        A1[Auth Screens]
        A2[Dashboard / Reports / Maps]
        A3[Report Form / Detail / Claim / NFC]
    end

    subgraph VM["ViewModel Layer"]
        V1[AuthViewModel]
        V2[DashboardViewModel]
        V3[ReportViewModel]
        V4[ClaimViewModel]
    end

    subgraph REPO["Repository Layer"]
        R1[AuthRepository]
        R2[ReportRepository]
        R3[MatchRepository]
        R4[ClaimRepository]
        R5[NotificationRepository]
        R6[ItemRepository]
    end

    subgraph DATA["Data Sources"]
        F1[(Firebase Auth)]
        F2[(Cloud Firestore)]
        F3[(Supabase Storage<br/>foto)]
    end

    subgraph SENSOR["Device / Sensor Layer"]
        S0[PhotoPicker<br/>Kamera + EXIF]
        S1[LocationHelper<br/>GPS + Maps]
        S2[NfcHelper<br/>NFC]
        S3[BiometricHelper<br/>Fingerprint]
        S4[ImageFeatureAnalyzer<br/>ML Kit + Color]
        S5[SimilarityScorer<br/>Matching]
    end

    A1 --> V1 --> R1 --> F1
    A2 --> V2 --> R2
    A3 --> V3 --> R2
    A3 --> V4 --> R4
    V2 --> R5
    R2 --> F2
    R4 --> F2
    R5 --> F2
    R2 --> F3
    A3 --> S0
    A2 --> S1
    A3 --> S1
    A3 --> S2
    A3 --> S3
    V3 --> S4
    R2 --> S5
```

### Pola yang dipakai

| Layer | Tanggung jawab | Contoh |
|---|---|---|
| **UI** | Render state, ambil input user, navigasi | `DashboardFragment`, `ReportFormActivity` |
| **ViewModel** | Menyimpan state layar, memanggil repository, expose `LiveData` | `ReportViewModel` |
| **Repository** | Satu-satunya pintu ke Firebase & sensor domain | `ReportRepository`, `ClaimRepository` |
| **Data Source** | Firebase SDK, ML Kit, sensor Android | Firestore, `ImageLabeler`, `FusedLocationProviderClient` |
| **Model** | POJO yang dipetakan langsung ke dokumen Firestore | `Report`, `MatchCandidate`, `Claim` |

Aturan penting:
- Activity/Fragment **tidak boleh** memanggil `FirebaseFirestore` langsung.
- Semua callback repository dibungkus interface `Callback<T>` agar mudah diganti / diuji.
- ViewModel memakai `AndroidViewModel` hanya jika butuh `Context` (mis. lokasi, biometric).

## 2. Struktur Firestore

### 2.1 Daftar koleksi

| Koleksi | Fungsi | Dokumen kunci |
|---|---|---|
| `users` | Profil pengguna | `uid` |
| `items` | Barang terdaftar milik pemilik + NFC tag | auto ID |
| `reports` | Laporan Lost / Found | auto ID |
| `reports/{id}/private` | Subkoleksi khusus pelapor; dok `verification` berisi jawaban verifikasi | `verification` |
| `matches` | Kandidat kecocokan Lost ↔ Found | auto ID |
| `claims` | Klaim & verifikasi serah terima | auto ID |
| `claimAttempts` | Jumlah jawaban verifikasi salah per pengklaim | `{reportId}_{uid}` |
| `notifications` | Notifikasi in-app per pengguna | auto ID |

### 2.2 ERD Logis

```mermaid
erDiagram
    USERS ||--o{ ITEMS : "memiliki"
    USERS ||--o{ REPORTS : "membuat"
    USERS ||--o{ NOTIFICATIONS : "menerima"
    ITEMS |o--o{ REPORTS : "dirujuk (nfcTagId)"
    REPORTS ||--o{ MATCHES : "lostReportId / foundReportId"
    MATCHES ||--o| CLAIMS : "matchId"
    CLAIMS ||--o{ NOTIFICATIONS : "memicu"

    USERS {
        string uid PK
        string name
        string email
        string photoUrl
        timestamp createdAt
    }
    ITEMS {
        string id PK
        string ownerId FK
        string name
        string category
        string color
        string description
        string photoUrl
        string nfcTagId
        timestamp createdAt
    }
    REPORTS {
        string id PK
        string type "LOST | FOUND"
        string reporterId FK
        string itemName
        string category
        string color
        string description
        string photoUrl
        string nfcTagId
        double latitude
        double longitude
        string address
        timestamp occurredAt
        string verificationQuestion
        string status
        array mlLabels
        string dominantColorHex
        timestamp createdAt
    }
    MATCHES {
        string id PK
        string lostReportId FK
        string foundReportId FK
        string ownerId FK
        string finderId FK
        double score
        string status "NEW | ACCEPTED | REJECTED"
        timestamp createdAt
    }
    CLAIMS {
        string id PK
        string matchId FK
        string reportId FK
        string ownerId FK
        string finderId FK
        int attempts
        string answer
        string status "PENDING | APPROVED | REJECTED | COMPLETED"
        bool ownerFingerprintVerified
        bool finderFingerprintVerified
        timestamp createdAt
    }
    NOTIFICATIONS {
        string id PK
        string userId FK
        string title
        string body
        string type "MATCH | CLAIM | HANDOVER | SYSTEM"
        string refId
        bool read
        timestamp createdAt
    }
```

### 2.3 Detail field

#### `users/{uid}`

| Field | Tipe | Keterangan |
|---|---|---|
| `uid` | string | sama dengan Firebase Auth UID |
| `name` | string | nama tampilan |
| `email` | string | email login |
| `photoUrl` | string? | opsional |
| `createdAt` | number | epoch millis |

#### `items/{itemId}`

| Field | Tipe | Keterangan |
|---|---|---|
| `id` | string | auto ID, disalin ke field agar mudah dipakai |
| `ownerId` | string | referensi `users.uid` |
| `name`, `category`, `color`, `description` | string | data barang |
| `photoUrl` | string? | Supabase Storage public URL (URL Firebase lama tetap dapat dibaca) |
| `nfcTagId` | string? | ID unik yang ditulis ke tag (null jika tanpa NFC) |
| `createdAt` | number | epoch millis |

#### `reports/{reportId}`

| Field | Tipe | Keterangan |
|---|---|---|
| `id` | string | auto ID |
| `type` | string | `LOST` / `FOUND` |
| `reporterId` | string | referensi `users.uid` |
| `reporterName` | string | denormalisasi untuk card feed |
| `itemName` | string | nama barang |
| `category` | string | mis. Elektronik, Dompet, Kunci, Tas, Dokumen |
| `color` | string | nama warna (mis. Hitam) |
| `description` | string | detail barang |
| `photoUrl` | string? | Supabase Storage public URL (URL Firebase lama tetap dapat dibaca) |
| `nfcTagId` | string? | terisi jika laporan dari scan NFC |
| `latitude`, `longitude` | number | koordinat pin |
| `address` | string? | nama tempat/alamat dari reverse geocode atau input pengguna (opsional, digunakan untuk pencarian lokasi) |
| `occurredAt` | number | waktu kejadian |
| `verificationQuestion` | string? | **khusus FOUND**: pertanyaan rahasia |
| `status` | string | `ACTIVE` → `MATCHED` → `CLAIMED` → `RETURNED` / `EXPIRED`; `CLOSED` (atau legacy `CANCELLED`) = dicabut pelapor dari `ACTIVE`/`MATCHED` |
| `mlLabels` | array<string> | top-5 label ML Kit |
| `dominantColorHex` | string? | warna dominan foto, mis. `#1A1A1A` |
| `createdAt` | number | epoch millis |

> `verificationAnswer` **tidak lagi** ada di dokumen report (#21). Field di `Report.java`
> ditandai `@Exclude` (hanya lokal) dan jawabannya ditulis ke subdoc di bawah.

#### `reports/{reportId}/private/verification`

| Field | Tipe | Keterangan |
|---|---|---|
| `answer` | string | **khusus FOUND**: jawaban verifikasi, sudah `trim` + lowercase (`AnswerNormalizer`). Ditulis dalam `WriteBatch` yang sama dengan report. Hanya pelapor yang bisa membaca. |

#### `matches/{matchId}`

| Field | Tipe | Keterangan |
|---|---|---|
| `id`, `lostReportId`, `foundReportId` | string | relasi laporan |
| `ownerId`, `finderId` | string | dua pihak |
| `itemName`, `photoUrl` | string | snapshot untuk kartu notifikasi |
| `score` | number | 0..1 |
| `status` | string | `NEW`, `ACCEPTED`, `REJECTED` |
| `createdAt` | number | epoch millis |

#### `claims/{claimId}`

| Field | Tipe | Keterangan |
|---|---|---|
| `id`, `matchId`, `reportId` | string | relasi |
| `ownerId`, `finderId` | string | dua pihak |
| `attempts` | number | jumlah jawaban salah sebelum klaim ini (maks 3, dihitung di klien) |
| `answer` | string | jawaban pengklaim (ternormalisasi); rules mencocokkannya dengan `private/verification` saat create |
| `status` | string | `PENDING`, `APPROVED`, `REJECTED`, `COMPLETED` |
| `ownerFingerprintVerified` | boolean | pemilik sudah verifikasi |
| `finderFingerprintVerified` | boolean | penemu sudah verifikasi |
| `createdAt` | number | epoch millis |

#### `claimAttempts/{reportId}_{uid}`

| field | tipe | keterangan |
|---|---|---|
| `reportId` | string | laporan temuan yang diklaim |
| `ownerId` | string | uid pengklaim (pemilik dokumen) |
| `count` | number | jawaban salah, naik 1 per percobaan; klaim ditolak rules jika `>= 3` |
| `updatedAt` | number | epoch ms |

Jawaban salah tidak membuat dokumen `claims` (ditolak rules), jadi batas 3 percobaan disimpan
di sini (plus salinan lokal SharedPreferences) agar tidak reset saat layar klaim dibuka ulang.
**Batasan demo:** penghitung ini ditulis oleh aplikasi resmi, bukan server. Klien yang
dimodifikasi bisa melewati penghitung dan menebak berulang kali (penolakan rules sudah memberi
tahu jawaban salah). Penegakan penuh butuh Cloud Function yang memeriksa jawaban dan menaikkan
`count` di server; ini di luar cakupan karena proyek tidak memakai Cloud Functions.

#### `notifications/{notificationId}`

| Field | Tipe | Keterangan |
|---|---|---|
| `userId` | string | penerima |
| `title`, `body` | string | isi notifikasi |
| `type` | string | `MATCH`, `CLAIM`, `HANDOVER`, `SYSTEM` |
| `refId` | string | id laporan / match / claim |
| `read` | boolean | status baca |
| `createdAt` | number | epoch millis |

### 2.4 Query dan Index

Implementasi scaffold sengaja memakai **equality filter + sort di klien** (`Collections.sort`)
agar tidak memerlukan composite index saat demo:

| Koleksi | Query aktual |
|---|---|
| `reports` | `whereEqualTo(status, "ACTIVE")` (+ `type` saat filter) |
| `reports` | `whereEqualTo(reporterId, uid)` |
| `matches` | `whereEqualTo(ownerId, uid)` |
| `matches` | `lost/foundReportId == id AND (ownerId == uid OR finderId == uid)` (`Filter.or`) |
| `claims` | `reportId == id AND finderId == uid` (serah terima) |
| `claims` | `reportId == id AND (ownerId == uid OR finderId == uid)` |
| `notifications` | `whereEqualTo(userId, uid)` |
| `items` | `whereEqualTo(ownerId, uid)` |
| `items` | `whereEqualTo(nfcTagId, tagId)` |

Jika nanti pindah ke query `orderBy` di server (untuk data besar), index komposit yang perlu dibuat:

| Collection | Fields | Query |
|---|---|---|
| `reports` | `status ASC, type ASC, createdAt DESC` | kandidat matching & feed |
| `reports` | `reporterId ASC, createdAt DESC` | laporan saya |
| `matches` | `ownerId ASC, createdAt DESC` | kandidat pemilik |
| `notifications` | `userId ASC, read ASC, createdAt DESC` | daftar notifikasi |
| `items` | `ownerId ASC, createdAt DESC` | barang saya |

### 2.5 Aturan keamanan (#21)

Sumber: [`firebase/firestore.rules`](../firebase/firestore.rules). Diuji otomatis di emulator
(`firebase/test`, 36 kasus lulus pada pengujian terakhir; 3 kasus baru masih menunggu JDK 21+);
hasil dan langkah uji manual di
[`docs/security-rules-test.md`](security-rules-test.md).

| Koleksi | Baca | Tulis |
|---|---|---|
| `users` | semua user login | hanya dokumen sendiri; tidak bisa dihapus |
| `items` | semua user login (lookup NFC) | hanya pemilik (`ownerId == uid`) |
| `reports` | semua user login | pelapor: ubah laporan sendiri (tipe tetap), cabut hanya status `ACTIVE`/`MATCHED`; pencabutan menolak match dan klaim `PENDING` terkait; laporan temuan boleh menunjuk laporan hilang aktif/matched milik user lain; pihak lain: hanya `status` → `MATCHED`/`CLAIMED`/`RETURNED`; `verificationAnswer` tidak boleh ditulis |
| `reports/{id}/private` | hanya pelapor | hanya pelapor (boleh dalam batch yang sama dengan create report) |
| `matches` | hanya `ownerId`/`finderId` | create oleh salah satu pihak, status `NEW`; update hanya `status` oleh peserta |
| `claims` | hanya `ownerId`/`finderId` | create oleh pengklaim hanya untuk report `FOUND` aktif/matched, `PENDING`, `finderId` = pelapor report, `answer` cocok, `claimAttempts.count < 3`; transisi status dikunci per peran |
| `claimAttempts` | hanya `ownerId` | create `count == 1` dengan id `{reportId}_{uid}`; update hanya `count + 1`; tidak bisa dihapus |
| `notifications` | hanya penerima | create oleh siapa saja (`read == false`); update hanya `read` oleh penerima |

Query ke `matches`/`claims` **wajib** memfilter uid peserta, karena Firestore menolak seluruh
query jika ada hasil yang tidak boleh dibaca.

> Keterbatasan tanpa Cloud Functions (Spark plan): batas 3 percobaan klaim di klien,
> notifikasi bisa dibuat ke siapa saja, status report bisa diubah pihak lain tanpa bukti
> klaim, dan email user terbaca semua user login. Detail di `docs/security-rules-test.md`.

## 3. Arsitektur Fitur AI Matching

```mermaid
sequenceDiagram
    participant U as User (Pemilik/Penemu)
    participant APP as ReportFormActivity
    participant REPO as ReportRepository
    participant ST as Supabase Storage
    participant FS as Firestore
    participant ML as ImageFeatureAnalyzer (ML Kit)
    participant SC as SimilarityScorer

    U->>APP: isi form + foto
    APP->>APP: dapatkan lokasi GPS
    APP->>REPO: createReport(report, bitmap)
    REPO->>ST: upload foto
    ST-->>REPO: downloadUrl
    REPO->>ML: analyze(bitmap)
    ML-->>REPO: labels[], dominantColor
    REPO->>FS: add reports/{id} (status ACTIVE)
    REPO->>FS: query reports lawan jenis (ACTIVE)
    FS-->>REPO: kandidat[]
    REPO->>SC: score(report, kandidat)
    SC-->>REPO: skor terbaik
    alt skor >= 0.55
        REPO->>FS: add matches/{id} + notifications (2 user)
        REPO->>FS: update status laporan = MATCHED
    end
    REPO-->>APP: selesai
    APP->>U: buka ReportDetailActivity
```

Keputusan desain:
- **Tanpa Cloud Functions** agar tidak perlu Blaze plan dan deploy server. Konsekuensi: matching
  hanya berjalan saat ada user membuat laporan; laporan lama dicek ulang saat laporan baru masuk.
- Query kandidat dibatasi `limit(20)` dan filter jenis berlawanan, status `ACTIVE`.
- Semua perhitungan skor deterministik dan tersimpan (`score`) sehingga bisa diaudit saat demo.
- `mlLabels` dan `dominantColorHex` disimpan agar matching berikutnya tidak perlu analisis ulang.

## 4. Arsitektur Sensor

### 4.1 GPS + OpenStreetMap (osmdroid)

| Komponen | Detail |
|---|---|
| Permission | `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION` |
| API lokasi | `FusedLocationProviderClient` (`play-services-location`) |
| Default | kampus ITS `-7.2819, 112.7951` bila izin ditolak |
| Peta | `org.osmdroid.views.MapView`, tile source `TileSourceFactory.MAPNIK` |
| Atribusi | `CopyrightOverlay` — © OpenStreetMap contributors (wajib) |
| Navigasi | Intent `geo:lat,lng`; fallback ke openstreetmap.org |
| API key | **tidak perlu** (tile OSM publik, butuh internet + User-Agent) |

### 4.2 NFC

| Komponen | Detail |
|---|---|
| Permission | `android.permission.NFC` |
| API | `NfcAdapter`, `Ndef`, `NdefFormatable`, foreground dispatch |
| Payload | NDEF URI `https://refind.app/i/{itemId}` + record teks `ReFind:{itemId}` |
| Alur tulis | `ItemFormActivity` → pilih "Tulis ke NFC" → tap tag → `NfcHelper.write` |
| Alur baca | `NfcScanActivity` → `NfcHelper.read` → lookup `items.nfcTagId` |
| Tanpa tag fisik | tombol "Simulasikan scan" (input ID manual) untuk demo |

### 4.3 Fingerprint (Biometric)

| Komponen | Detail |
|---|---|
| API | `androidx.biometric.BiometricPrompt` |
| Syarat | device punya biometric terdaftar (`BiometricManager.canAuthenticate`) |
| Fallback | PIN/pola device (`setAllowedAuthenticators(BIOMETRIC_WEAK \| DEVICE_CREDENTIAL)`) |
| Pemakaian | konfirmasi serah terima oleh penemu & pemilik |
| Data | tidak ada sidik jari yang disimpan; hanya hasil autentikasi lokal |

## 5. Struktur Package Android (Java)

```
com.refind.app
├── ReFindApp.java              # Application: konfigurasi Firebase + osmdroid
├── data
│   ├── model
│   │   ├── User.java
│   │   ├── Item.java
│   │   ├── Report.java
│   │   ├── MatchCandidate.java
│   │   ├── Claim.java
│   │   └── AppNotification.java
│   └── repository
│       ├── AuthRepository.java
│       ├── ItemRepository.java
│       ├── ReportRepository.java
│       ├── MatchRepository.java
│       ├── ClaimRepository.java
│       └── NotificationRepository.java
├── ml
│   ├── ImageFeatureAnalyzer.java  # ML Kit labeling + warna dominan
│   └── SimilarityScorer.java      # skor kemiripan
├── sensor
│   ├── LocationHelper.java
│   ├── NfcHelper.java
│   └── BiometricHelper.java
├── ui
│   ├── SplashActivity.java
│   ├── MainActivity.java
│   ├── auth/LoginActivity.java, RegisterActivity.java, AuthViewModel.java
│   ├── dashboard/DashboardFragment.java, DashboardViewModel.java
│   ├── report/ReportFormActivity.java, ReportDetailActivity.java,
│   │        ReportsFragment.java, ReportAdapter.java, ReportViewModel.java
│   ├── maps/MapsFragment.java, LocationPickerActivity.java   # osmdroid MapView
│   ├── notification/NotificationsFragment.java, NotificationAdapter.java
│   ├── profile/ProfileFragment.java
│   ├── item/ItemsActivity.java, ItemFormActivity.java, ItemAdapter.java
│   ├── nfc/NfcScanActivity.java
│   ├── claim/ClaimActivity.java, ClaimViewModel.java
│   └── common/UiUtils.java
└── util
    ├── Constants.java
    ├── DateUtils.java
    ├── FirebaseConfig.java
    ├── PhotoPicker.java           # kamera + galeri + EXIF + FileProvider
    ├── RepositoryCallback.java
    └── StorageUtils.java
```

## 6. Alur Data Kunci

1. **Lapor hilang**: form → validasi → pilih/ambil foto (`PhotoPicker`) → analisis ML lokal →
   upload foto (non-fatal jika Supabase belum dikonfigurasi) → simpan report → matching → kandidat +
   notifikasi (jika ada) → detail.
2. **Lapor temuan**: sama, ditambah pertanyaan & jawaban verifikasi (wajib).
2a. **Aku menemukan barang ini**: di detail laporan hilang milik orang lain, tombol ini membuka
   form temuan yang sudah terisi nama/kategori/warna. Setelah dikirim, laporan temuan langsung
   dipasangkan ke laporan hilang itu (match dibuat tanpa ambang skor, AI matching dilewati) dan
   pemilik mendapat notifikasi "Seseorang menemukan barangmu". Pemilik tetap harus lolos
   pertanyaan verifikasi.
3. **Scan NFC**: tag → `nfcTagId` → lookup item → notifikasi pemilik + penemu → klaim.
4. **Klaim**: pemilik bisa klaim langsung dari laporan hilangnya sendiri (atau dari laporan temuan) →
   menjawab pertanyaan (maks 3x) → fingerprint pemilik → claim `APPROVED`, report temuan **dan**
   report hilang pasangannya `CLAIMED`, match `ACCEPTED` → penemu konfirmasi fingerprint → kedua
   report `RETURNED`, claim `COMPLETED`. Laporan `CLAIMED`/`RETURNED` keluar dari daftar aktif dan
   tetap terlihat di Profil → Laporan saya.
4a. **Kandidat cocok** (`MatchDetailActivity`): notifikasi match, kartu kandidat Dashboard, dan
   "Lihat kandidat" di detail laporan membuka satu layar yang sama untuk pemilik dan penemu (skor,
   alasan, dua laporan berdampingan, peta dua pin). Pemilik: "Bukan milikku" / "Ini barangku";
   penemu hanya menunggu, lalu "Konfirmasi serah terima" setelah klaim disetujui.
   Matching juga mempertimbangkan laporan `MATCHED`, dan kedua laporan ditandai `MATCHED`.
   Skor tanpa bukti barang (nama/deskripsi atau label foto tidak ada yang sama) dibatasi 45%,
   dan kategori "Lainnya" hanya dihitung setengah, supaya barang berbeda di lokasi yang sama
   tidak dianggap cocok.
   Saat klaim disetujui, kandidat lain dari laporan hilang yang sama ditandai `REJECTED`, laporan
   temuannya kembali `ACTIVE`, dan penemunya diberi tahu.
4b. **Cabut laporan**: pelapor menekan "Cabut laporan" → report `CLOSED` (keluar dari daftar &
   matching) dan match `NEW` miliknya ditandai `REJECTED`.
5. **Notifikasi**: dokumen `notifications` realtime → unread dot pada bottom nav → daftar
   notifikasi → buka detail. Badge angka jumlah belum dibaca dan FCM masih rencana (#24).

## 7. Batasan Desain (jujur untuk laporan)

- Matching di klien hanya melibatkan maksimal 20 kandidat terbaru; bukan pencarian global.
- Jawaban verifikasi tersimpan di Firestore dan bisa dibaca klien lain; untuk produksi wajib
  dipindahkan ke server/Cloud Function.
- Push notification (FCM) belum diaktifkan penuh; notifikasi in-app realtime + unread dot sudah
  berfungsi.
- Foto baru memakai bucket publik Supabase `refind-photos`; URL publiknya disimpan di Firestore.
  Jika unggah gagal, timeout koneksi 15 detik dan kegagalan bersifat **non-fatal** (ditandai
  `@Exclude photoUploadFailed` secara lokal): label ML Kit tetap diekstrak dari foto lokal dan
  laporan/barang tetap tersimpan tanpa URL foto. URL Firebase lama tetap dapat dibaca.
- Policy demo mengizinkan role `anon` mengunggah JPEG ke jalur `reports/` atau `items/` pada bucket
  tersebut. Karena Firebase Auth tidak memberikan identitas kepada Supabase, upload ini tidak
  mengikat objek ke Firebase user dan rentan disalahgunakan; produksi memerlukan backend verifier.
- AI memakai ML Kit Image Labeling on-device (gratis, tanpa API key) + heuristik warna/teks;
  bukan model embedding khusus.

## 8. Status Implementasi dan Tindak Lanjut

Bagian ini memisahkan **rancangan bagian 2** (dokumen ini) dari **pekerjaan implementasi/QA**
yang dilacak sebagai GitHub Issues. Rancangan bagian 2 sudah selesai; sisa di bawah adalah
implementasi, deploy, QA, dan dokumentasi turunan yang perlu PIC masing-masing.

### 8.1 Rancangan vs implementasi

| Komponen rancangan | Implementasi di repo | Status |
|---|---|---|
| Struktur Firestore + ERD | `docs/02` + `data/model/*` | Selesai |
| Design system & UI Dark Magenta | `DESIGN.md`, `docs/figma/*`, `res/*` | Selesai (PR #27) |
| Repository layer | `data/repository/*` | Selesai |
| ViewModel layer | `ui/**/*ViewModel` | Selesai |
| Kamera & foto | `util/PhotoPicker`, `FileProvider`, `StorageUtils` | Selesai (fallback non-fatal) |
| Search laporan & unit test | `ReportViewModel`, `ReportSearchFilterTest` | Selesai (6 unit test lulus) |
| AI matching | `ml/ImageFeatureAnalyzer`, `SimilarityScorer`, `MatchRepository`, `ReportDetailActivity` | Selesai (PR #30: skor %, chip alasan, 7 unit test) |
| GPS + osmdroid | `sensor/LocationHelper`, `MapView` | Selesai; reverse geocode lanjut (#23) |
| NFC | `sensor/NfcHelper` | Kode selesai; uji tag fisik belum (#19) |
| Fingerprint | `sensor/BiometricHelper` | Kode selesai; uji device belum (#20) |
| Security & Storage rules | `firebase/firestore.rules`, `firebase/test`, `supabase/storage-setup.sql` | Rules Firestore diperketat (36 tes emulator lulus, #21); setup bucket Supabase siap diterapkan & diuji |
| Index Firestore | filter & sort client-side | Tidak diperlukan untuk demo |
| Expiry laporan (`EXPIRED`) | - | Belum diimplementasikan (opsional) |
| FCM push | - | Belum (opsional; notifikasi in-app + unread dot sudah) |
| Chat koordinasi | - | Di luar scope demo |

### 8.2 Issue Figma (desain)

Filter label:
[label `figma`](https://github.com/oooryzaaa/FP_PEMMOB_REFIND/issues?q=is%3Aissue+label%3Afigma).

| # | Layar / tugas | Prioritas | State yang harus ada | Status |
|---|---|---|---|---|
| 1 | Form laporan - hilang | P1 | Kosong, terisi, error field wajib | Selesai |
| 2 | Form laporan - temuan | P1 | Pilihan NFC, terisi, error | Selesai |
| 3 | Pilih lokasi | P1 | Izin ditolak, pin dipindah | Selesai |
| 4 | Detail kandidat | P1 | Kecocokan tinggi (87%), tanpa foto (72%) | Selesai |
| 5 | Scan NFC | P1 | Siap, berhasil, gagal (3 kali) | Selesai |
| 6 | Klaim - pertanyaan verifikasi | P1 | Menunggu, salah, ditolak | Selesai |
| 7 | Serah terima - fingerprint | P1 | Menunggu, gagal PIN, sukses Returned | Selesai |
| 8 | Login dan register | P2 | Error login, data belum valid | Selesai |
| 9 | Barang saya + daftarkan NFC | P2 | Kosong, berhasil tulis, gagal | Selesai |
| 10 | Notifikasi | P2 | Ada notifikasi, kosong | Selesai |
| 11 | Profil | P3 | Default | Selesai |
| 12 | Prototype alur demo | P1 | Alur demo tersambung | Belum mulai |
| 13 | DESIGN.md dari Figma | P2 | Dokumen lengkap | Selesai (PR #27) |

### 8.3 Issue aplikasi (coding)

Filter label:
[label `aplikasi`](https://github.com/oooryzaaa/FP_PEMMOB_REFIND/issues?q=is%3Aissue+is%3Aopen+label%3Aaplikasi).
Checklist lengkap ada di masing-masing issue; tabel ini ringkasannya.

| # | Tugas | Sudah ada | Sisa pekerjaan | Status |
|---|---|---|---|---|
| 15 | Setup Firebase & Supabase Storage | Struktur project, konfigurasi Firebase dan `local.properties`, `supabase/storage-setup.sql` | Aktifkan Auth/Firestore di Firebase, terapkan setup bucket Supabase, uji upload | Belum mulai |
| 16 | Autentikasi | Register/login/logout, simpan profil, cek sesi | Uji dengan Firebase asli, rapikan pesan error | Dikerjakan |
| 17 | Form Lost/Found | Form, kamera (`PhotoPicker`) + galeri, fallback upload, lokasi, pertanyaan verifikasi | Time picker, chip kategori (Figma), QA state error | Dikerjakan |
| 18 | AI matching | ML Kit, warna dominan, skor %, chip alasan, link kandidat lawan, 7 unit test (`SimilarityScorerTest`) | QA tuning skor dengan data live | Selesai (PR #30) |
| 19 | NFC | Form barang, tulis tag + simulasi, scan + simulasi | Uji tag fisik, tag read-only, NFC mati, 3 kali gagal | Dikerjakan |
| 20 | Klaim & fingerprint | 3 percobaan, BiometricPrompt, handover, status returned | Uji device, fallback PIN, cegah klaim ganda, tampilkan status klaim | Dikerjakan |
| 21 | Keamanan | Rules per peran, jawaban di subdoc private, query di-scope, 36 tes emulator | Hapus data lama, publish rules, uji 2 akun di HP | Dikerjakan |
| 22 | Feed/detail/peta | Feed + filter + search + unit test, dashboard 5 laporan aktif, detail + peta, marker | Jarak laporan, loading/empty lengkap, daftar kandidat, uji offline | Dikerjakan |
| 23 | GPS/lokasi | FusedLocation, picker, fallback ITS | Reverse geocode mengisi `address` dan dapat diedit; uji izin ditolak/GPS mati | Dikerjakan |
| 24 | Notifikasi | In-app realtime, unread dot nav, mark all read, buka detail | Badge angka, FCM opsional, tandai satu dibaca, uji background | Dikerjakan |
| 25 | QA & demo | Build & unit test sukses, README | Test matrix, data demo, uji end-to-end, video, APK final | Belum mulai |
| 26 | Dokumentasi | Flow, database, UI/UX, `DESIGN.md` (#13), mockup, CONTRIBUTING, README | Regenerate ekspor final & laporan akhir | Dikerjakan |

Ringkasan status label:

- **Selesai**: #1–#11, #13, #18.
- **Belum mulai**: #12 (prototype Figma), #25.
- **Dikerjakan** (kode tersedia, penyempurnaan/QA berjalan): #15, #16, #17, #19, #20, #21, #22,
  #23, #24, #26.
- **Tracking keseluruhan**: issue #14.

### 8.4 Urutan pengerjaan yang disarankan (H-2 menuju 8 Desember)

1. **#15 & #21 Firebase + Supabase Storage** (Alfa) — terapkan bucket/policy Supabase, deploy `firestore.rules`, dan uji akses.
2. **#17 & #23 Form & Dashboard polish** (Erlinda) — kategori chip, pertanyaan NFC pada form temuan, isi field `address`, avatar Dashboard.
3. **#12 Prototype Figma** — sambungkan garis klik antar layar P1 di tab Prototype Figma.
4. **#19 NFC** dan **#20 Klaim/fingerprint** — uji langsung di HP fisik (2 akun).
5. **#25 QA/demo** dan **#26 Dokumentasi final** — uji end-to-end, rekam video demo, APK final, dan regenerate ekspor DOCX/PDF.

### 8.5 Kesimpulan bagian 2

Tidak ada lagi pekerjaan **rancangan** yang tersisa untuk bagian 2. Seluruh sisa pekerjaan di
8.2 dan 8.3 adalah implementasi, deploy, QA, atau dokumentasi turunan. Jika tim mengubah
koleksi/field saat coding, dokumen ini wajib diperbarui agar rancangan dan implementasi tetap
sinkron.
