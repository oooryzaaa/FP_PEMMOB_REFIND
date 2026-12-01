# ReFind — Rancangan UI/UX

## 1. Prinsip Desain

1. **Cepat dipakai saat panik** — aksi utama "Lapor Hilang" dan "Scan NFC" selalu ≤ 2 tap dari
   Dashboard.
2. **Jelas status barang** — setiap laporan punya badge warna: `HILANG` (merah), `TEMUAN`
   (hijau), `MATCHED` (kuning), `RETURNED` (abu).
3. **Satu tugas per layar** — form dibuat bertahap, tidak menumpuk semua field sekaligus.
4. **Percaya tapi terverifikasi** — klaim selalu lewat pertanyaan rahasia + fingerprint.
5. **Ramah satu tangan** — aksi utama di bawah layar, bottom navigation untuk 5 menu utama.

## 2. Design System

### 2.1 Warna

| Token | Hex | Pemakaian |
|---|---|---|
| `primary` | `#0F766E` | tombol utama, ikon aktif, AppBar |
| `onPrimary` | `#FFFFFF` | teks di atas primary |
| `primaryContainer` | `#CCFBF1` | chip aktif, highlight kartu |
| `secondary` | `#F59E0B` | aksen, badge match, FAB Scan NFC |
| `background` | `#F8FAFC` | latar layar |
| `surface` | `#FFFFFF` | kartu, sheet, input |
| `onSurface` | `#0F172A` | teks utama |
| `onSurfaceVariant` | `#64748B` | teks sekunder |
| `outline` | `#CBD5E1` | border input, divider |
| `error` | `#DC2626` | error, badge HILANG |
| `success` | `#16A34A` | badge TEMUAN |
| `warning` | `#D97706` | badge MATCHED |

### 2.2 Tipografi

| Gaya | Ukuran | Berat | Pemakaian |
|---|---|---|---|
| Headline | 28sp | 700 | judul layar onboarding / auth |
| Title | 20sp | 600 | judul section, AppBar |
| Subtitle | 16sp | 600 | judul kartu |
| Body | 14sp | 400 | isi |
| Caption | 12sp | 400 | metadata, label kecil |
| Label | 14sp | 500 | tombol |

Font: Roboto (default Android) agar tidak menambah aset.

### 2.3 Spasi dan Bentuk

- Grid 4dp; margin layar 16dp; jarak antar section 24dp.
- Kartu radius **16dp**, input radius **12dp**, tombol utama radius **12dp**, FAB radius 16dp.
- Elevasi kartu: 0–2dp (flat modern); bottom nav: 3dp.
- Ikon: Material Icons 24dp.

### 2.4 Komponen

| Komponen | Spesifikasi |
|---|---|
| **Primary Button** | tinggi 52dp, full-width, teks 14sp bold |
| **Text Field** | `TextInputLayout` outline, radius 12dp, ikon kiri, helper/error text |
| **Report Card** | foto 88×88 (radius 12dp), nama, chip kategori, lokasi, waktu, badge status |
| **Status Chip** | radius 999dp, padding 8×4dp, teks 11sp bold |
| **Quick Action Card** | ikon 28dp dalam lingkaran 48dp, judul + subjudul, tinggi 96dp |
| **Bottom Navigation** | 5 item: Dashboard, Laporan, Peta, Notifikasi, Profil; badge angka pada Notifikasi |
| **Empty State** | ilustrasi ikon 64dp abu, judul 16sp, deskripsi 13sp, CTA opsional |
| **Loading** | skeleton card / `CircularProgressIndicator` di tengah |

## 3. Layar dan Wireframe

Legenda: `[ ]` tombol/field, `( )` ikon, `▭` kartu, `★` aksi utama.

### 3.1 Splash

```
┌──────────────────────────────┐
│                              │
│            (ReFind)          │
│          ReFind — Lost &     │
│            Found AI          │
│                              │
│         [ spinner ]          │
└──────────────────────────────┘
```

Cek sesi FirebaseAuth → Dashboard atau Login. Jika `google-services.json` belum dipasang,
tampilkan dialog konfigurasi dan tutup aplikasi dengan pesan jelas.

### 3.2 Login

```
┌──────────────────────────────┐
│ (logo)      ReFind           │
│ Masuk untuk menemukan kembali │
│                              │
│ Email                        │
│ ┌──────────────────────────┐ │
│ │ ✉  nama@email.com        │ │
│ └──────────────────────────┘ │
│ Password                     │
│ ┌──────────────────────────┐ │
│ │ 🔒 ••••••••          👁  │ │
│ └──────────────────────────┘ │
│                              │
│ ★ [        Masuk         ]   │
│ Belum punya akun? Daftar     │
└──────────────────────────────┘
```

State: loading (button disabled + spinner), error via Snackbar, sukses → `MainActivity`.

### 3.3 Register

```
┌──────────────────────────────┐
│ ←  Buat Akun                 │
│                              │
│ Nama lengkap                 │
│ [ 👤  Nama kamu            ] │
│ Email                        │
│ [ ✉  nama@email.com        ] │
│ Password                     │
│ [ 🔒  minimal 6 karakter   ] │
│                              │
│ ★ [      Daftar Akun      ]  │
│ Sudah punya akun? Masuk      │
└──────────────────────────────┘
```

### 3.4 Dashboard

```
┌──────────────────────────────┐
│ Halo, Oryza 👋        (🔔 3) │
│ Temukan kembali barangmu.     │
│                              │
│ ┌────────┐ ┌────────┐        │
│ │ 2      │ │ 1      │        │
│ │Aktif   │ │Match   │        │
│ └────────┘ └────────┘        │
│                              │
│ Aksi cepat                   │
│ ┌────────┐ ┌────────┐        │
│ │ (🗺)   │ │ (🔎)   │        │
│ │Hilang  │ │Temuan  │        │
│ └────────┘ └────────┘        │
│ ┌────────┐ ┌────────┐        │
│ │ (🏷)   │ │ (📡)   │        │
│ │Barang  │ │Scan NFC│        │
│ └────────┘ └────────┘        │
│                              │
│ Laporan saya        Lihat >  │
│ ▭ [img] Dompet hitam   HILANG│
│ ▭ [img] Kunci motor    MATCH │
└──────────────────────────────┘
```

Bottom nav aktif di Dashboard. FAB kecil `+` (Lapor cepat) opsional.

### 3.5 Laporan (Feed)

```
┌──────────────────────────────┐
│ Laporan                      │
│ [Semua] [Hilang] [Temuan]    │
│                              │
│ ▭ [img] Dompet hitam  HILANG │
│   Elektronik · 200 m         │
│   "Dompet kulit hitam..."    │
│                              │
│ ▭ [img] Kunci motor   TEMUAN │
│   Aksesoris · 1.2 km         │
│   "Ditemukan di parkiran..." │
└──────────────────────────────┘
```

Filter chip memanggil ulang query `reports` + `type`.

### 3.6 Form Laporan (Lost / Found)

```
┌──────────────────────────────┐
│ ←  Lapor Barang Hilang       │
│ ┌──────────────────────────┐ │
│ │   [ + Tambah Foto ]      │ │
│ └──────────────────────────┘ │
│ Nama barang                  │
│ [ Dompet hitam             ] │
│ Kategori              ▾      │
│ [ Elektronik               ] │
│ Warna                        │
│ [ Hitam                    ] │
│ Deskripsi                    │
│ [ Ciri-ciri, isi barang... ] │
│ Waktu kejadian       ▾       │
│ [ 01 Des 2026, 10:00       ] │
│ Lokasi                       │
│ ┌──────────────────────────┐ │
│ │   (peta kecil + pin)     │ │
│ └──────────────────────────┘ │
│ [ Geser pin di peta ]        │
│                              │
│ *Khusus Temuan:              │
│ Pertanyaan verifikasi        │
│ [ Isi pertanyaan rahasia   ] │
│ Jawaban rahasia              │
│ [ Isi jawaban              ] │
│                              │
│ ★ [      Simpan Laporan   ]  │
└──────────────────────────────┘
```

Validasi: nama, kategori, deskripsi (min 10 karakter), lokasi wajib; foto opsional untuk Lost,
disarankan untuk Found. Saat simpan: progress "Menganalisis foto & mencari kecocokan…".

### 3.7 Pilih Lokasi

```
┌──────────────────────────────┐
│ ←  Pilih Lokasi    [ Simpan ]│
│                              │
│ ┌──────────────────────────┐ │
│ │      (PETA GOOGLE)       │ │
│ │           📍             │ │
│ │    (pin di tengah)       │ │
│ └──────────────────────────┘ │
│ Geser peta untuk mengatur    │
│ titik lokasi barang.         │
│ [ (◎) Gunakan lokasi saya ]  │
└──────────────────────────────┘
```

### 3.8 Detail Laporan

```
┌──────────────────────────────┐
│ ←  Detail Laporan      (⋮)   │
│ ┌──────────────────────────┐ │
│ │        FOTO BARANG       │ │
│ └──────────────────────────┘ │
│ Dompet hitam        [HILANG] │
│ Elektronik · Hitam           │
│ "Dompet kulit isi KTP..."    │
│                              │
│ ┌──────────────────────────┐ │
│ │  (PETA LOKASI)           │ │
│ └──────────────────────────┘ │
│ 📍 Dekat Perpustakaan ITS    │
│ 🕒 01 Des 2026 · 10:00       │
│                              │
│ ✓ AI Cocok dengan 1 laporan  │
│ ▭ [img] Kunci motor  92%     │
│                              │
│ ★ [     Ini Barang Saya   ]  │
│ [ Buka di Google Maps ]      │
└──────────────────────────────┘
```

Tombol claim hanya muncul jika laporan bukan milik user dan ada kandidat match.

### 3.9 Scan NFC

```
┌──────────────────────────────┐
│ ←  Scan NFC                  │
│                              │
│          (  NFC  )           │
│      Tempelkan tag NFC       │
│      ke punggung HP          │
│                              │
│   [ Simulasikan scan ]       │
└──────────────────────────────┘
```

Animasi pulsing; saat tag terbaca → loading → detail barang / form found.

### 3.10 Klaim & Verifikasi

```
┌──────────────────────────────┐
│ ←  Klaim Barang              │
│ Pertanyaan dari penemu:      │
│ "Apa warna dompetnya?"       │
│                              │
│ Jawaban                      │
│ [ Hitam                    ] │
│ Percobaan: 1/3               │
│                              │
│ ★ [     Verifikasi Klaim  ]  │
└──────────────────────────────┘
```

Salah 3× → klaim ditolak. Benar → step fingerprint.

```
┌──────────────────────────────┐
│ ←  Verifikasi Pemilik        │
│          (fingerprint)       │
│   Sentuh sensor sidik jari   │
│   untuk mengonfirmasi        │
│                              │
│ [ Gunakan PIN perangkat ]    │
└──────────────────────────────┘
```

### 3.11 Serah Terima (sisi penemu)

```
┌──────────────────────────────┐
│ Konfirmasi Serah Terima      │
│ Barang: Dompet hitam         │
│ Pemilik: Oryza Q.            │
│                              │
│ Pastikan barang sesuai klaim │
│ [ ✓ Barang sesuai ]          │
│                              │
│ ★ [ Verifikasi Fingerprint ] │
└──────────────────────────────┘
```

### 3.12 Notifikasi

```
┌──────────────────────────────┐
│ Notifikasi        Tandai ✓   │
│                              │
│ ● Kandidat match 92%         │
│   Dompet hitam mirip dengan  │
│   laporan temuan di ITS.     │
│   2 menit lalu               │
│                              │
│   Klaim disetujui            │
│   Penemu menyetujui klaim    │
│   kamu.                      │
│   1 jam lalu                 │
└──────────────────────────────┘
```

### 3.13 Barang Saya + Form Barang

```
┌──────────────────────────────┐
│ ←  Barang Saya          (+)  │
│ ▭ [img] Dompet hitam         │
│   NFC: TERSEDIA              │
│ ▭ [img] Kunci motor          │
│   NFC: —                     │
└──────────────────────────────┘

┌──────────────────────────────┐
│ ←  Daftarkan Barang          │
│ [ + Tambah Foto ]            │
│ Nama barang      [         ] │
│ Kategori         [         ▾]│
│ Warna            [         ] │
│ Deskripsi        [         ] │
│ [ ] Hubungkan NFC Tag        │
│                              │
│ ★ [   Simpan Barang      ]   │
└──────────────────────────────┘
```

Jika toggle NFC aktif → setelah simpan, minta tap tag → tulis NDEF → update `items.nfcTagId`.

### 3.14 Profil

```
┌──────────────────────────────┐
│ (avatar)  Oryza Q.           │
│           oryza@email.com    │
│                              │
│ ▭ Barang terdaftar      3 >  │
│ ▭ Laporan saya          5 >  │
│ ▭ Bantuan & panduan        > │
│ ▭ Tentang ReFind           > │
│                              │
│ [ Keluar ]                   │
└──────────────────────────────┘
```

## 4. Navigasi

- **Bottom navigation** hanya di `MainActivity` (5 tab).
- Layar form/detail/claim dibuka sebagai **Activity baru** (back stack standar Android).
- Setelah login sukses: `LoginActivity` di-`finish()` dan buka `MainActivity` dengan
  `FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_CLEAR_TASK`.
- Setelah simpan laporan: buka `ReportDetailActivity`, form di-`finish()`.

## 5. State Wajib di Setiap Layar Data

| State | Tampilan |
|---|---|
| Loading | shimmer/skeleton atau `CircularProgressIndicator` |
| Empty | ikon + "Belum ada laporan" + CTA "Buat laporan" |
| Error | pesan singkat + tombol "Coba lagi" |
| Offline | banner abu "Kamu sedang offline" (Firestore cache tetap jalan) |
| Sukses | Snackbar singkat, kembali ke list / detail |

## 6. Aksesibilitas

- Kontras teks minimal 4.5:1 (primary `#0F766E` di atas putih lolos AA).
- Target sentuh minimal 48×48dp.
- Semua ikon punya `contentDescription`; input punya label yang terhubung (`labelFor`).
- Ukuran teks mengikuti `sp`, layout pakai `ScrollView` agar tidak terpotong saat font besar.
- Jangan mengandalkan warna saja untuk status (badge punya teks "HILANG"/"TEMUAN").

## 7. Pemetaan Layar → Implementasi

| Layar | Layout XML | Activity/Fragment |
|---|---|---|
| Splash | `activity_splash.xml` | `SplashActivity` |
| Login | `activity_login.xml` | `LoginActivity` |
| Register | `activity_register.xml` | `RegisterActivity` |
| Dashboard | `fragment_dashboard.xml` | `DashboardFragment` |
| Laporan | `fragment_reports.xml` | `ReportsFragment` |
| Peta | `fragment_maps.xml` | `MapsFragment` |
| Notifikasi | `fragment_notifications.xml` | `NotificationsFragment` |
| Profil | `fragment_profile.xml` | `ProfileFragment` |
| Form laporan | `activity_report_form.xml` | `ReportFormActivity` |
| Detail laporan | `activity_report_detail.xml` | `ReportDetailActivity` |
| Pilih lokasi | `activity_location_picker.xml` | `LocationPickerActivity` |
| Scan NFC | `activity_nfc_scan.xml` | `NfcScanActivity` |
| Klaim | `activity_claim.xml` | `ClaimActivity` |
| Barang saya | `activity_items.xml` | `ItemsActivity` |
| Form barang | `activity_item_form.xml` | `ItemFormActivity` |
| Main shell | `activity_main.xml` | `MainActivity` |
| Item kartu laporan | `item_report.xml` | `ReportAdapter` |
| Item notifikasi | `item_notification.xml` | `NotificationAdapter` |
| Item barang | `item_item.xml` | `ItemAdapter` |

Mockup interaktif semua layar ada di `mockups/refind-mockup.html` (buka di browser).
Untuk presentasi online, deploy folder mockup dengan `mockups/deploy-surge.ps1`.
